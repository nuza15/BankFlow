package bankflow.service;

import bankflow.data.Database;
import bankflow.data.TaskRepository;
import bankflow.model.*;
import java.time.LocalDate;

/**
 * The System Scheduler. At the end of every day, each unfinished non-recurring task is moved to the
 * next day and its priority is raised one level. Recurring tasks are not moved: their unfinished
 * occurrence simply stays incomplete and the next occurrence appears as scheduled.
 */
public class SchedulerService {
    private final TaskRepository repository;
    private final TaskController controller;

    public SchedulerService(TaskRepository repository, TaskController controller) {
        this.repository = repository;
        this.controller = controller;
    }

    /** Runs the end-of-day rule for one day; returns the number of rescheduled tasks. */
    public int runEndOfDay(LocalDate day) {
        Database db = repository.getDatabase();
        int moved = 0;
        for (Task t : repository.findOverdue(day)) {
            rescheduleTask(t, day);
            moved++;
        }
        for (Task t : repository.findAll())
            if (t instanceof RecurringTask r) r.generate(day, db.todo());
        repository.flush();
        return moved;
    }

    private void rescheduleTask(Task t, LocalDate day) {
        Priority oldP = t.getPriority();
        t.reschedule(day, day.plusDays(1));
        t.escalatePriority();
        controller.log(t, null, "Auto-rescheduled", day + " / " + oldP, day.plusDays(1) + " / " + t.getPriority());
    }

    /**
     * Processes every day that ended since the last run (e.g. the application was closed over the
     * weekend). Returns the total number of rescheduled tasks. Safe to call repeatedly.
     */
    public int catchUp(LocalDate today) {
        Database db = repository.getDatabase();
        LocalDate last = db.getLastProcessedDay();
        if (last == null) last = today.minusDays(1);
        int total = 0;
        for (LocalDate d = last.plusDays(1); d.isBefore(today); d = d.plusDays(1)) total += runEndOfDay(d);
        if (!last.isAfter(today.minusDays(1))) db.setLastProcessedDay(today.minusDays(1));
        repository.flush();
        return total;
    }
}
