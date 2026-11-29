package bankflow.data;

import bankflow.model.Task;
import java.time.LocalDate;
import java.util.List;

public interface TaskRepository {
    Database getDatabase();
    void save(Task t);
    void delete(Task t);
    List<Task> findAll();
    List<Task> findByDate(LocalDate d);
    /** Non-recurring tasks scheduled on {@code day} that are not completed. */
    List<Task> findOverdue(LocalDate day);
    /** Writes all data to persistent storage. */
    void flush();
    /** Re-reads everything from storage (other users may have changed data). */
    default void reload() { }
    /** Short description of where the data lives, shown in the status bar. */
    default String describe() { return "local file"; }
}
