package bankflow.service;

import bankflow.model.*;
import java.time.LocalDate;

/** Moves a task to another day; undo moves it back. */
public final class RescheduleCommand implements Command {
    private final TaskController tasks;
    private final Task task;
    private final LocalDate from, to;
    private final boolean occurrenceOnly;
    private final TeamMember by;

    public RescheduleCommand(TaskController tasks, Task task, LocalDate from, LocalDate to, boolean occurrenceOnly, TeamMember by) {
        this.tasks = tasks; this.task = task; this.from = from; this.to = to; this.occurrenceOnly = occurrenceOnly; this.by = by;
    }

    @Override public String description() { return "“" + task.getTitle() + "” moved to " + to; }
    @Override public void execute() { tasks.reschedule(task, from, to, occurrenceOnly, by); }
    @Override public void undo() { tasks.reschedule(task, to, from, occurrenceOnly, by); }
}
