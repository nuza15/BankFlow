package bankflow.service;

import bankflow.model.*;
import java.time.LocalDate;

/** Moves a task (or one occurrence of a recurring task) to another status; undo moves it back. */
public final class ChangeStatusCommand implements Command {
    private final TaskController tasks;
    private final Task task;
    private final LocalDate day;
    private final Status from, to;
    private final TeamMember by;

    public ChangeStatusCommand(TaskController tasks, Task task, LocalDate day, Status from, Status to, TeamMember by) {
        this.tasks = tasks; this.task = task; this.day = day; this.from = from; this.to = to; this.by = by;
    }

    @Override public String description() { return "“" + task.getTitle() + "” → " + to.getName(); }
    @Override public void execute() { tasks.changeStatus(task, day, to, by); }
    @Override public void undo() { tasks.changeStatus(task, day, from, by); }
}
