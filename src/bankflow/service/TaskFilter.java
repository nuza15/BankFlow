package bankflow.service;

import bankflow.model.*;

/** Search text plus filter criteria; all criteria are combined with AND. */
public class TaskFilter {
    private String keyword = "";
    private boolean onlyMine;
    private TeamMember assignee;
    private Project project;
    private Priority priority;
    private TaskType type;
    private User currentUser;
    private boolean hideCompleted;

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword == null ? "" : keyword.trim(); }
    public boolean isOnlyMine() { return onlyMine; }
    public void setOnlyMine(boolean onlyMine) { this.onlyMine = onlyMine; }
    public TeamMember getAssignee() { return assignee; }
    public void setAssignee(TeamMember assignee) { this.assignee = assignee; }
    public Project getProject() { return project; }
    public void setProject(Project project) { this.project = project; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public TaskType getType() { return type; }
    public void setType(TaskType type) { this.type = type; }
    public void setCurrentUser(User currentUser) { this.currentUser = currentUser; }
    /** When true, tasks (or occurrences) that are marked as done are left out of the result. */
    public boolean isHideCompleted() { return hideCompleted; }
    public void setHideCompleted(boolean hideCompleted) { this.hideCompleted = hideCompleted; }

    public boolean isActive() {
        return !keyword.isEmpty() || onlyMine || assignee != null || project != null || priority != null || type != null;
    }

    public boolean matches(Task t) {
        if (onlyMine && (currentUser == null || !t.getAssignees().contains(currentUser))) return false;
        if (assignee != null && !t.getAssignees().contains(assignee)) return false;
        if (project != null && !project.equals(t.getProject())) return false;
        if (priority != null && t.getPriority() != priority) return false;
        if (type != null && !type.equals(t.getType())) return false;
        if (!keyword.isEmpty()) {
            String k = keyword.toLowerCase();
            StringBuilder hay = new StringBuilder(t.getTitle()).append(' ').append(t.getDescription());
            if (t.getProject() != null) hay.append(' ').append(t.getProject().getName());
            if (t.getType() != null) hay.append(' ').append(t.getType().getName());
            for (TeamMember m : t.getAssignees()) hay.append(' ').append(m.getFullName());
            if (!hay.toString().toLowerCase().contains(k)) return false;
        }
        return true;
    }
}
