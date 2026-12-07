package bankflow.service;

import bankflow.data.Database;
import bankflow.data.TaskRepository;
import bankflow.model.*;

/** Administrator-only operations: projects, team members, task types and statuses. */
public class AdminController {
    private final TaskRepository repository;
    private final Database db;

    public AdminController(TaskRepository repository) {
        this.repository = repository;
        this.db = repository.getDatabase();
    }

    private void requireAdmin(User by) {
        if (by == null || !by.isAdmin()) throw new SecurityException("Only an administrator can do this.");
    }

    private static String need(String s, String what) {
        if (s == null || s.isBlank()) throw new IllegalArgumentException(what + " is required.");
        return s.trim();
    }

    // ---------------------------------------------------------------- projects
    public Project createProject(String name, String description, User by) {
        requireAdmin(by);
        name = need(name, "The project name");
        for (Project p : db.getProjects()) if (p.getName().equalsIgnoreCase(name)) throw new IllegalArgumentException("A project with this name already exists.");
        Project p = new Project(db.nextId(), name, description == null ? "" : description.trim());
        db.getProjects().add(p);
        repository.flush();
        return p;
    }

    public void updateProject(Project p, String name, String description, User by) {
        requireAdmin(by);
        name = need(name, "The project name");
        for (Project o : db.getProjects()) if (o != p && o.getName().equalsIgnoreCase(name)) throw new IllegalArgumentException("A project with this name already exists.");
        p.setName(name);
        p.setDescription(description == null ? "" : description.trim());
        repository.flush();
    }

    public void setArchived(Project p, boolean archived, User by) {
        requireAdmin(by);
        p.setArchived(archived);
        repository.flush();
    }

    public int countTasks(Project p) {
        int n = 0;
        for (Task t : db.getTasks()) if (p.equals(t.getProject())) n++;
        return n;
    }

    /** Deletes a project; its tasks move to {@code replacement} (or lose their project if null). */
    public void deleteProject(Project p, Project replacement, User by) {
        requireAdmin(by);
        for (Task t : db.getTasks()) if (p.equals(t.getProject())) t.setProject(replacement);
        db.getProjects().remove(p);
        repository.flush();
    }

    // ---------------------------------------------------------------- team members
    public TeamMember createUser(String fullName, String username, String email, String password, boolean admin, User by) {
        requireAdmin(by);
        fullName = need(fullName, "The full name");
        username = need(username, "The username");
        if (password == null || password.length() < 6) throw new IllegalArgumentException("The password needs at least 6 characters.");
        if (db.findUser(username) != null) throw new IllegalArgumentException("That username is already taken.");
        String mail = email == null ? "" : email.trim();
        TeamMember m = admin ? new Administrator(db.nextId(), fullName, username, mail, password, true)
                : new TeamMember(db.nextId(), fullName, username, mail, password, true);
        db.getUsers().add(m);
        repository.flush();
        return m;
    }

    public void updateUser(User u, String fullName, String email, User by) {
        requireAdmin(by);
        u.setFullName(need(fullName, "The full name"));
        u.setEmail(email == null ? "" : email.trim());
        repository.flush();
    }

    public void setActive(User u, boolean active, User by) {
        requireAdmin(by);
        if (u.equals(by) && !active) throw new IllegalArgumentException("You cannot deactivate your own account.");
        u.setActive(active);
        repository.flush();
    }

    public void resetPassword(User u, String newPassword, User by) {
        requireAdmin(by);
        if (newPassword == null || newPassword.length() < 6) throw new IllegalArgumentException("The password needs at least 6 characters.");
        u.setPassword(newPassword);
        repository.flush();
    }

    // ---------------------------------------------------------------- task types
    public TaskType addType(String name, User by) {
        requireAdmin(by);
        name = need(name, "The type name");
        for (TaskType t : db.getTaskTypes()) if (t.getName().equalsIgnoreCase(name)) throw new IllegalArgumentException("This type already exists.");
        TaskType t = new TaskType(db.nextId(), name);
        db.getTaskTypes().add(t);
        repository.flush();
        return t;
    }

    public void renameType(TaskType t, String name, User by) {
        requireAdmin(by);
        t.setName(need(name, "The type name"));
        repository.flush();
    }

    public void deleteType(TaskType t, User by) {
        requireAdmin(by);
        for (Task task : db.getTasks()) if (t.equals(task.getType())) throw new IllegalStateException("This type is used by existing tasks and cannot be deleted.");
        db.getTaskTypes().remove(t);
        repository.flush();
    }

    // ---------------------------------------------------------------- statuses
    public Status addStatus(String name, User by) {
        requireAdmin(by);
        name = need(name, "The status name");
        for (Status s : db.getStatuses()) if (s.getName().equalsIgnoreCase(name)) throw new IllegalArgumentException("This status already exists.");
        Status s = new Status(db.nextId(), name, false);
        db.getStatuses().add(s);
        repository.flush();
        return s;
    }

    public void renameStatus(Status s, String name, User by) {
        requireAdmin(by);
        if (s.isDefaultStatus()) throw new IllegalStateException("The default statuses cannot be renamed.");
        s.setName(need(name, "The status name"));
        repository.flush();
    }

    /** Deletes a custom status; tasks and occurrences using it return to To Do. */
    public void deleteStatus(Status s, User by) {
        requireAdmin(by);
        if (s.isDefaultStatus()) throw new IllegalStateException("The default statuses cannot be deleted.");
        for (Task t : db.getTasks()) {
            if (s.equals(t.getStatus())) t.setStatus(db.todo());
            if (t instanceof RecurringTask r) for (Occurrence o : r.getOccurrences()) if (s.equals(o.getStatus())) o.setStatus(db.todo());
        }
        db.getStatuses().remove(s);
        repository.flush();
    }
}
