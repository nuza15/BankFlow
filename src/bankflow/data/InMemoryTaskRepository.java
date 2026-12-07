package bankflow.data;

import bankflow.model.Task;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Queries over the in-memory {@link Database}; subclasses decide how it is persisted. */
public abstract class InMemoryTaskRepository implements TaskRepository {
    protected Database db;

    @Override public Database getDatabase() { return db; }

    @Override public void save(Task t) {
        if (!db.getTasks().contains(t)) db.getTasks().add(t);
        flush();
    }

    @Override public void delete(Task t) {
        db.getTasks().remove(t);
        db.getHistory().removeIf(h -> h.getTask().equals(t));
        flush();
    }

    @Override public List<Task> findAll() { return new ArrayList<>(db.getTasks()); }

    @Override public List<Task> findByDate(LocalDate d) {
        List<Task> out = new ArrayList<>();
        for (Task t : db.getTasks()) if (t.occursOn(d)) out.add(t);
        return out;
    }

    @Override public List<Task> findOverdue(LocalDate day) {
        List<Task> out = new ArrayList<>();
        for (Task t : db.getTasks())
            if (!t.isRecurring() && t.occursOn(day) && !t.getStatus().equals(db.completed())) out.add(t);
        return out;
    }
}
