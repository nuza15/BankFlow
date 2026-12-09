package bankflow.data;

import bankflow.model.*;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** In-memory data container. The repository persists this object to disk. */
public class Database implements Serializable {
    private static final long serialVersionUID = 2L;

    private final List<User> users = new ArrayList<>();
    private final List<Project> projects = new ArrayList<>();
    private final List<TaskType> taskTypes = new ArrayList<>();
    private final List<Status> statuses = new ArrayList<>();
    private final List<Task> tasks = new ArrayList<>();
    private final List<HistoryEntry> history = new ArrayList<>();
    private int nextId = 1;
    private LocalDate lastProcessedDay;

    private transient java.util.function.IntSupplier idSource;

    /** Lets a storage backend (MySQL) hand out ids, so several clients never clash. */
    public void setIdSource(java.util.function.IntSupplier source) { this.idSource = source; }

    public int nextId() { return idSource != null ? idSource.getAsInt() : nextId++; }

    /** Empties everything (used before reloading from storage). */
    public void clearAll() {
        users.clear(); projects.clear(); taskTypes.clear(); statuses.clear(); tasks.clear(); history.clear();
        lastProcessedDay = null;
    }

    public List<User> getUsers() { return users; }
    public List<Project> getProjects() { return projects; }
    public List<TaskType> getTaskTypes() { return taskTypes; }
    public List<Status> getStatuses() { return statuses; }
    public List<Task> getTasks() { return tasks; }
    public List<HistoryEntry> getHistory() { return history; }
    public LocalDate getLastProcessedDay() { return lastProcessedDay; }
    public void setLastProcessedDay(LocalDate d) { this.lastProcessedDay = d; }

    private Status defaultAt(int index) {
        int n = 0;
        for (Status s : statuses) if (s.isDefaultStatus()) { if (n++ == index) return s; }
        throw new IllegalStateException("Default statuses missing");
    }
    public Status todo() { return defaultAt(0); }
    public Status inProgress() { return defaultAt(1); }
    public Status completed() { return defaultAt(2); }

    public User findUser(String username) {
        for (User u : users) if (u.getUsername().equalsIgnoreCase(username)) return u;
        return null;
    }

    public Task findTask(int id) {
        for (Task t : tasks) if (t.getId() == id) return t;
        return null;
    }

    /** False for data files written by an older version of the app (some lists come back null). */
    public boolean isValid() {
        return users != null && projects != null && taskTypes != null && statuses != null && tasks != null && history != null;
    }

    /** Adds the default statuses and demo data when the database is first created. */
    public void initializeDefaults() {
        if (statuses.isEmpty()) seed();
    }

    private void seed() {
        LocalDate today = LocalDate.now();
        statuses.add(new Status(nextId(), "To Do", true));
        statuses.add(new Status(nextId(), "In Progress", true));
        statuses.add(new Status(nextId(), "Completed", true));

        String[] typeNames = {"KYC Review", "Loan Processing", "Fraud Investigation",
                "Compliance Reporting", "Customer Request", "Reconciliation"};
        for (String n : typeNames) taskTypes.add(new TaskType(nextId(), n));
        TaskType kyc = taskTypes.get(0), loan = taskTypes.get(1), fraud = taskTypes.get(2),
                comp = taskTypes.get(3), cust = taskTypes.get(4), rec = taskTypes.get(5);

        Project pLoans = new Project(nextId(), "Loan Processing", "Retail and mortgage loan applications");
        Project pComp = new Project(nextId(), "Compliance and Audit", "AML, KYC and regulatory reporting");
        Project pBranch = new Project(nextId(), "Branch Operations", "Day-to-day branch work");
        projects.add(pLoans); projects.add(pComp); projects.add(pBranch);

        Administrator admin = new Administrator(nextId(), "Emma Carter", "admin", "emma@bankflow.local", "admin123", true);
        TeamMember emily = new TeamMember(nextId(), "Emily Stone", "emily", "emily@bankflow.local", "emily123", true);
        TeamMember james = new TeamMember(nextId(), "James Walker", "james", "james@bankflow.local", "james123", true);
        TeamMember oliver = new TeamMember(nextId(), "Oliver Reed", "oliver", "oliver@bankflow.local", "oliver123", true);
        users.add(admin); users.add(emily); users.add(james); users.add(oliver);

        add(new OneTimeTask(nextId(), admin), "Verify KYC documents", "Check passport, proof of address and source of funds for the new customer.",
                kyc, Priority.HIGH, 90, pLoans, todo(), List.of(today), List.of(emily), List.of());
        add(new OneTimeTask(nextId(), admin), "Review mortgage application #2041", "Full credit review before committee.",
                loan, Priority.HIGH, 120, pLoans, inProgress(), List.of(today), List.of(emily, james),
                List.of("Check income documents:1", "Verify property valuation:1", "Credit score check:1", "Prepare decision memo:0"));
        add(new OneTimeTask(nextId(), admin), "Investigate card dispute #771", "Customer reports an unknown card payment abroad.",
                fraud, Priority.MEDIUM, 60, pComp, inProgress(), List.of(today), List.of(james), List.of("Request merchant data:1", "Contact cardholder:0", "File chargeback:0"));
        add(new OneTimeTask(nextId(), admin), "Update customer address", "",
                cust, Priority.LOW, 20, pBranch, todo(), List.of(today), List.of(oliver), List.of());
        add(new OneTimeTask(nextId(), admin), "Update loan-rate disclosure", "New rates published by the treasury.",
                comp, Priority.HIGH, 45, pComp, todo(), List.of(today.plusDays(1)), List.of(emily), List.of());
        add(new OneTimeTask(nextId(), admin), "Quarterly access review", "Review system access rights of the branch team.",
                comp, Priority.MEDIUM, 120, pComp, todo(), List.of(today.plusDays(3)), List.of(james), List.of());
        add(new OneTimeTask(nextId(), admin), "Close dormant accounts batch", "",
                cust, Priority.LOW, 60, pBranch, todo(), List.of(today.plusDays(5)), List.of(oliver), List.of());
        add(new RecurringTask(nextId(), admin, new RecurrenceRule(Frequency.DAILY, 1)), "Reconcile ATM cash - Branch 4", "Count and reconcile the ATM cassette.",
                rec, Priority.MEDIUM, 45, pBranch, todo(), List.of(today.minusDays(3)), List.of(oliver), List.of());
        add(new RecurringTask(nextId(), admin, new RecurrenceRule(Frequency.WEEKLY, 1)), "Prepare weekly AML report", "Compile suspicious activity indicators for compliance.",
                comp, Priority.LOW, 60, pComp, todo(), List.of(today), List.of(james), List.of());
        seedHistory(today, admin, List.of(emily, james, oliver), List.of(kyc, loan, fraud, comp, cust, rec), List.of(pLoans, pComp, pBranch));
        lastProcessedDay = today.minusDays(1);
    }

    /**
     * Finished work from the two previous sprints and the start of the current one, with a realistic audit trail,
     * so that the Sprint and Insights screens show something meaningful on a fresh installation.
     */
    private void seedHistory(LocalDate today, Administrator admin, List<TeamMember> team, List<TaskType> types, List<Project> projs) {
        Sprint current = Sprint.of(today);
        // sprint offset, day inside the sprint, title, type, priority, minutes, project, member
        Object[][] done = {
            {-2, 0, "Onboard new branch teller", 4, Priority.MEDIUM, 120, 2, 0}, {-2, 1, "KYC refresh: corporate clients", 0, Priority.HIGH, 180, 1, 1},
            {-2, 2, "Reconcile month-end ledger", 5, Priority.HIGH, 150, 2, 2}, {-2, 4, "Review overdraft limits", 1, Priority.MEDIUM, 90, 0, 0},
            {-2, 7, "Investigate duplicate payment", 2, Priority.HIGH, 120, 1, 1}, {-2, 8, "Update branch opening hours notice", 4, Priority.LOW, 30, 2, 2},
            {-2, 10, "Quarterly AML sample check", 3, Priority.MEDIUM, 180, 1, 1},
            {-1, 0, "Approve small-business loan batch", 1, Priority.HIGH, 240, 0, 0}, {-1, 1, "Fix customer address mismatches", 4, Priority.LOW, 60, 2, 2},
            {-1, 2, "Chargeback request #702", 2, Priority.MEDIUM, 90, 1, 1}, {-1, 3, "ATM cash audit: Branch 2", 5, Priority.MEDIUM, 120, 2, 2},
            {-1, 5, "Sanctions list screening", 3, Priority.HIGH, 150, 1, 1}, {-1, 7, "Mortgage valuation follow-ups", 1, Priority.MEDIUM, 120, 0, 0},
            {-1, 8, "Archive closed accounts", 4, Priority.LOW, 90, 2, 2}, {-1, 10, "Fraud alert rule review", 2, Priority.HIGH, 120, 1, 1},
            {0, 0, "Prepare credit committee pack", 1, Priority.HIGH, 150, 0, 0}, {0, 1, "KYC: new retail customers", 0, Priority.MEDIUM, 90, 0, 0},
            {0, 2, "Reconcile suspense account", 5, Priority.MEDIUM, 120, 2, 2}, {0, 3, "Update FX rate sheet", 4, Priority.LOW, 30, 2, 2},
            {0, 4, "Review failed transfers", 2, Priority.HIGH, 100, 1, 1}, {0, 5, "Customer complaint #1190", 4, Priority.MEDIUM, 60, 2, 2},
        };
        for (Object[] r : done) {
            Sprint sp = current;
            for (int i = 0; i > (int) r[0]; i--) sp = sp.previous();
            LocalDate date = sp.start().plusDays((int) r[1]);
            if (!date.isBefore(today)) continue;   // never in the future
            TeamMember who = team.get((int) r[7]);
            Task t = new OneTimeTask(nextId(), admin);
            add(t, (String) r[2], "", types.get((int) r[3]), (Priority) r[4], (int) r[5], projs.get((int) r[6]), completed(), List.of(date), List.of(who), List.of());
            history.add(new HistoryEntry(nextId(), t, admin, "Task created", "", t.getTitle(), date.minusDays(2).atTime(9, 0)));
            history.add(new HistoryEntry(nextId(), t, who, "Status changed", "To Do", "In Progress", date.atTime(9, 30)));
            history.add(new HistoryEntry(nextId(), t, who, "Status changed", "In Progress", "Completed", date.atTime(11 + (int) r[5] / 60 + ((int) r[1] % 3), 15)));
        }
    }

    private void add(Task t, String title, String desc, TaskType type, Priority p, int minutes, Project project,
                     Status status, List<LocalDate> dates, List<TeamMember> assignees, List<String> subtasks) {
        t.setTitle(title); t.setDescription(desc); t.setType(type); t.setPriority(p);
        t.setEstimatedMinutes(minutes); t.setProject(project); t.setStatus(status);
        t.setDates(dates); t.setAssignees(assignees);
        for (String s : subtasks) {
            int i = s.lastIndexOf(':');
            Subtask st = new Subtask(nextId(), s.substring(0, i));
            st.setCompleted(s.endsWith(":1"));
            t.addSubtask(st);
        }
        tasks.add(t);
    }
}
