package bankflow;

import bankflow.data.Database;
import bankflow.data.TaskRepository;
import bankflow.model.TeamMember;
import bankflow.service.*;
import java.awt.Window;

/** Shared services and the logged-in user, passed to every screen. */
public class AppContext {
    private final TaskRepository repository;
    private final TaskController tasks;
    private final AdminController admin;
    private final SchedulerService scheduler;
    private final AuthService auth;
    private final UndoManager undo = new UndoManager();
    private TeamMember user;
    private Runnable refreshAll = () -> { };
    private Window frame;

    public AppContext(TaskRepository repository) {
        this.repository = repository;
        this.tasks = new TaskController(repository);
        this.admin = new AdminController(repository);
        this.scheduler = new SchedulerService(repository, tasks);
        this.auth = new AuthService(repository);
    }

    public TaskRepository repository() { return repository; }
    public Database db() { return repository.getDatabase(); }
    public Database database() { return db(); }
    public void save() { repository.flush(); }
    public TaskController tasks() { return tasks; }
    public AdminController admin() { return admin; }
    public SchedulerService scheduler() { return scheduler; }
    public AuthService auth() { return auth; }
    public TeamMember user() { return user; }
    public void setUser(TeamMember user) { this.user = user; undo.clear(); }
    /** Undo / redo history of the logged-in user's actions. */
    public UndoManager undo() { return undo; }
    public EventBus events() { return tasks.events(); }
    /**
     * Reloads all data from storage (changes by other users) and re-binds the logged-in user.
     * Returns false if the user's account no longer exists or was deactivated.
     */
    public boolean reloadFromStorage() {
        repository.reload();
        if (user == null) return true;
        var fresh = repository.getDatabase().findUser(user.getUsername());
        if (fresh instanceof TeamMember m && m.isActive()) { user = m; return true; }
        return false;
    }

    public Window frame() { return frame; }
    public void setFrame(Window frame) { this.frame = frame; }
    public void setRefreshAll(Runnable r) { this.refreshAll = r; }
    public void refreshAll() { refreshAll.run(); }

    private java.util.function.Consumer<String> toaster = m -> { };
    public void setToaster(java.util.function.Consumer<String> t) { this.toaster = t; }
    /** Shows a short non-blocking confirmation message in the main window. */
    public void toast(String message) { toaster.accept(message); }
}
