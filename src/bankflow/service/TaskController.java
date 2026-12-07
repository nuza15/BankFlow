package bankflow.service;

import bankflow.data.Database;
import bankflow.data.TaskRepository;
import bankflow.model.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/** Application logic for tasks: create, edit, delete, status, rescheduling, notes, search. */
public class TaskController {
    private final TaskRepository repository;
    private final Database db;
    private final EventBus events = new EventBus();

    public TaskController(TaskRepository repository) {
        this.repository = repository;
        this.db = repository.getDatabase();
    }

    /** Listeners register here to hear about changes (toasts, refreshing, statistics...). */
    public EventBus events() { return events; }

    // ------------------------------------------------------------------ create / update / delete
    public Task createTask(TaskRequest req, TeamMember by) {
        validate(req);
        Task t = req.getRule() == null ? new OneTimeTask(db.nextId(), by)
                : new RecurringTask(db.nextId(), by, req.getRule());
        t.setStatus(db.todo());
        apply(t, req);
        for (String n : req.getNoteTexts()) t.addNote(new Note(db.nextId(), n, by));
        log(t, by, "Task created", "", t.getTitle());
        repository.save(t);
        events.publish(new TaskEvent.Created(t, by));
        return t;
    }

    public void updateTask(Task t, TaskRequest req, TeamMember by) {
        requireManage(t, by);
        validate(req);
        String oldTitle = t.getTitle(), oldPrio = t.getPriority().toString(), oldType = String.valueOf(t.getType()),
                oldProject = String.valueOf(t.getProject()), oldAssignees = t.getAssignees().toString(),
                oldDates = t.getDates().toString(), oldMinutes = String.valueOf(t.getEstimatedMinutes());
        Status oldStatus = t.getStatus();
        apply(t, req);
        diff(t, by, "Title changed", oldTitle, t.getTitle());
        diff(t, by, "Priority changed", oldPrio, t.getPriority().toString());
        diff(t, by, "Type changed", oldType, String.valueOf(t.getType()));
        diff(t, by, "Project changed", oldProject, String.valueOf(t.getProject()));
        diff(t, by, "Assignment changed", oldAssignees, t.getAssignees().toString());
        diff(t, by, "Dates changed", oldDates, t.getDates().toString());
        diff(t, by, "Estimate changed", oldMinutes, String.valueOf(t.getEstimatedMinutes()));
        if (!t.isRecurring() && req.getStatus() != null && !req.getStatus().equals(oldStatus)) {
            t.changeStatus(req.getStatus());
            log(t, by, "Status changed", oldStatus.getName(), req.getStatus().getName());
        }
        repository.flush();
    }

    public void deleteTask(Task t, TeamMember by) {
        requireManage(t, by);
        repository.delete(t);
        events.publish(new TaskEvent.Deleted(t, by));
    }

    // ------------------------------------------------------------------ workflow
    public void changeStatus(Task t, LocalDate day, Status s, TeamMember by) {
        requireManage(t, by);
        if (s == null) throw new IllegalArgumentException("Select a status.");
        Status old = t.getStatusOn(day, db.todo());
        if (old.equals(s)) return;
        t.setStatusOn(day, s);
        log(t, by, "Status changed", old.getName(), s.getName() + (t.isRecurring() ? " (" + day + ")" : ""));
        repository.flush();
        events.publish(new TaskEvent.StatusChanged(t, day, old, s, by));
    }

    /** Marks the occurrence on {@code day} as done (status Completed). */
    public void markDone(Task t, LocalDate day, TeamMember by) { changeStatus(t, day, db.completed(), by); }

    public void reschedule(Task t, LocalDate from, LocalDate to, boolean occurrenceOnly, TeamMember by) {
        requireManage(t, by);
        if (from.equals(to)) return;
        if (t instanceof RecurringTask r && !occurrenceOnly) r.rescheduleSeries(ChronoUnit.DAYS.between(from, to));
        else t.reschedule(from, to);
        log(t, by, "Rescheduled", from.toString(), to.toString() + (t.isRecurring() && !occurrenceOnly ? " (series)" : ""));
        repository.flush();
        events.publish(new TaskEvent.Rescheduled(t, from, to, by));
    }

    public void addNote(Task t, String text, TeamMember by) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException("A note cannot be empty.");
        t.addNote(new Note(db.nextId(), text.trim(), by));
        log(t, by, "Note added", "", text.trim());
        repository.flush();
    }

    // ------------------------------------------------------------------ queries
    public List<Task> tasksOn(LocalDate day, TaskFilter f) {
        Status todo = db.todo(), completed = db.completed();
        return repository.findByDate(day).stream().filter(f::matches)
                .filter(t -> !f.isHideCompleted() || !t.getStatusOn(day, todo).equals(completed))
                .sorted(Comparator.comparing(Task::getPriority).reversed().thenComparing(Task::getTitle))
                .collect(Collectors.toList());
    }

    public List<Task> search(TaskFilter f) {
        LocalDate today = LocalDate.now();
        Status completed = db.completed();
        return repository.findAll().stream().filter(f::matches)
                // a finished one-time task leaves the lists; a recurring series stays (only single days are finished)
                .filter(t -> !f.isHideCompleted() || t.isRecurring() || !completed.equals(t.getStatus()))
                .sorted(Comparator.comparing((Task t) -> t.getNextDate(today)).thenComparing(Comparator.comparing(Task::getPriority).reversed()))
                .collect(Collectors.toList());
    }

    public List<HistoryEntry> historyOf(Task t) {
        return db.getHistory().stream().filter(h -> h.getTask().equals(t))
                .sorted(Comparator.comparing(HistoryEntry::getTimestamp).reversed()).collect(Collectors.toList());
    }

    // ------------------------------------------------------------------ helpers
    public void log(Task t, User by, String action, String oldValue, String newValue) {
        db.getHistory().add(new HistoryEntry(db.nextId(), t, by, action, oldValue, newValue));
    }

    private void diff(Task t, User by, String action, String oldV, String newV) {
        if (!Objects.equals(oldV, newV)) log(t, by, action, oldV, newV);
    }

    private void requireManage(Task t, TeamMember by) {
        if (by == null || !by.canManage(t))
            throw new SecurityException("You do not have permission to change this task.");
    }

    private void validate(TaskRequest r) {
        if (r.getTitle() == null || r.getTitle().isBlank()) throw new IllegalArgumentException("The title is required.");
        if (r.getType() == null) throw new IllegalArgumentException("Select a task type.");
        if (r.getPriority() == null) throw new IllegalArgumentException("Select a priority.");
        if (r.getEstimatedMinutes() <= 0) throw new IllegalArgumentException("The estimated duration must be greater than zero.");
        if (r.getDates().isEmpty()) throw new IllegalArgumentException("Add at least one execution date.");
    }

    private void apply(Task t, TaskRequest r) {
        t.setTitle(r.getTitle().trim());
        t.setDescription(r.getDescription() == null ? "" : r.getDescription().trim());
        t.setType(r.getType());
        t.setPriority(r.getPriority());
        t.setEstimatedMinutes(r.getEstimatedMinutes());
        t.setProject(r.getProject());
        t.setAssignees(r.getAssignees());
        t.setDates(r.getDates());
        if (t instanceof RecurringTask rt && r.getRule() != null) rt.setRule(r.getRule());
        for (Subtask s : r.getSubtasks()) if (s.getId() == 0) s.assignId(db.nextId());
        t.setSubtasks(r.getSubtasks());
    }
}
