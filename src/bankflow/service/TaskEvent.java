package bankflow.service;

import bankflow.model.*;
import java.time.LocalDate;

/** Things that happen to tasks. Published on the {@link EventBus}; screens and services listen without the controller knowing them. */
public sealed interface TaskEvent {
    Task task();

    record Created(Task task, User by) implements TaskEvent { }
    record StatusChanged(Task task, LocalDate day, Status from, Status to, User by) implements TaskEvent { }
    record Rescheduled(Task task, LocalDate from, LocalDate to, User by) implements TaskEvent { }
    record Deleted(Task task, User by) implements TaskEvent { }
}
