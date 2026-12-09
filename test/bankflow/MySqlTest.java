package bankflow;

import bankflow.data.*;
import bankflow.model.*;
import bankflow.service.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;

/**
 * Tests the MySQL storage against a real server. Needs bankflow-test.properties (see README) and an EMPTY database.
 * Run: java -cp "bankflow.jar:lib/*" bankflow.MySqlTest path/to/bankflow-test.properties
 */
public class MySqlTest {
    static int failures = 0;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS  " : "FAIL  ") + name); if (!ok) failures++; }

    static TaskRequest req(String title, Priority p, LocalDate date, RecurrenceRule rule, Database db) {
        TaskRequest r = new TaskRequest();
        r.setTitle(title); r.setType(db.getTaskTypes().get(0)); r.setPriority(p);
        r.setDates(new ArrayList<>(List.of(date))); r.setRule(rule);
        return r;
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("bankflow.config", args[0]);
        StorageConfig cfg = StorageConfig.load();
        LocalDate today = LocalDate.now();

        MySqlTaskRepository r1 = new MySqlTaskRepository(cfg);
        Database db1 = r1.getDatabase();
        check("empty database is seeded with demo data", db1.getUsers().size() == 4 && db1.getTasks().size() == 9);

        MySqlTaskRepository r2 = new MySqlTaskRepository(cfg);
        Database db2 = r2.getDatabase();
        check("second client loads the same data", db2.getTasks().size() == 9 && db2.getStatuses().size() == 3 && db2.getProjects().size() == 3);
        check("password survives the round trip", new AuthService(r2).login("admin", "admin123") != null && new AuthService(r2).login("admin", "x") == null);
        check("roles are restored", db2.findUser("admin") instanceof Administrator && !(db2.findUser("emily") instanceof Administrator));

        TaskController tc1 = new TaskController(r1), tc2 = new TaskController(r2);
        Administrator admin1 = (Administrator) db1.findUser("admin"), admin2 = (Administrator) db2.findUser("admin");
        SchedulerService sched1 = new SchedulerService(r1, tc1);

        // create a task with subtasks and a note
        TaskRequest rq = req("DB test task", Priority.LOW, today, null, db1);
        rq.setProject(db1.getProjects().get(0));
        rq.setAssignees(new ArrayList<>(List.of((TeamMember) db1.findUser("emily"), (TeamMember) db1.findUser("james"))));
        rq.getSubtasks().add(new Subtask(0, "first")); rq.getSubtasks().add(new Subtask(0, "second"));
        rq.getNoteTexts().add("hello \u10E5\u10D0\u10E0\u10D7\u10E3\u10DA\u10D8 note");
        Task t1 = tc1.createTask(rq, admin1);

        // a recurring task with one completed occurrence and a moved occurrence
        RecurringTask rec = (RecurringTask) tc1.createTask(req("DB recurring", Priority.MEDIUM, today, new RecurrenceRule(Frequency.DAILY, 1), db1), admin1);
        tc1.changeStatus(rec, today, db1.completed(), admin1);
        tc1.reschedule(rec, today.plusDays(2), today.plusDays(9), true, admin1);

        // a second client changes a DIFFERENT task at the same time
        Task other2 = db2.findTask(db2.getTasks().get(0).getId());
        tc2.changeStatus(other2, today, db2.inProgress(), admin2);

        // new client sees both clients' changes (incremental writes do not overwrite each other)
        MySqlTaskRepository r3 = new MySqlTaskRepository(cfg);
        Database db3 = r3.getDatabase();
        Task l1 = db3.findTask(t1.getId());
        check("new task is stored", l1 != null && l1.getTitle().equals("DB test task") && l1.getPriority() == Priority.LOW);
        check("assignees, project and subtasks are stored", l1.getAssignees().size() == 2 && l1.getProject() != null && l1.getSubtasks().size() == 2);
        check("unicode note is stored", l1.getNotes().size() == 1 && l1.getNotes().get(0).getText().contains("\u10E5\u10D0\u10E0\u10D7\u10E3\u10DA\u10D8"));
        check("history is stored", !new TaskController(r3).historyOf(l1).isEmpty());
        RecurringTask lr = (RecurringTask) db3.findTask(rec.getId());
        check("recurring rule and occurrences are stored", lr.getRule().getFrequency() == Frequency.DAILY
                && lr.getStatusOn(today, db3.todo()).equals(db3.completed()) && lr.getStatusOn(today.plusDays(1), db3.todo()).equals(db3.todo()));
        check("moved occurrence survives", !lr.occursOn(today.plusDays(2)) && lr.occursOn(today.plusDays(9)) && lr.getStart().equals(today));
        check("change by the other client is kept too", db3.findTask(other2.getId()).getStatus().equals(db3.inProgress()));

        // ids are unique across clients
        Task a = tc1.createTask(req("id A", Priority.LOW, today, null, db1), admin1);
        Task b = tc2.createTask(req("id B", Priority.LOW, today, null, db2), admin2);
        check("clients never create the same id", a.getId() != b.getId());

        // reload shows the other client's work
        r1.reload();
        check("reload() loads other clients' tasks", r1.getDatabase().findTask(b.getId()) != null && r1.getDatabase().getTasks().size() == r3.getDatabase().getTasks().size() + 2);

        // scheduler writes to the database
        Database d1 = r1.getDatabase();
        TaskController tcx = new TaskController(r1);
        SchedulerService sx = new SchedulerService(r1, tcx);
        Task victim = d1.findTask(t1.getId());
        int moved = sx.runEndOfDay(today);
        MySqlTaskRepository r4 = new MySqlTaskRepository(cfg);
        Task v4 = r4.getDatabase().findTask(t1.getId());
        check("auto-reschedule is stored (date and priority)", moved > 0 && v4.occursOn(today.plusDays(1)) && v4.getPriority() == Priority.MEDIUM);
        check("scheduler history entry has no user", new TaskController(r4).historyOf(v4).stream().anyMatch(h -> h.getUser() == null));
        check("last processed day is stored", r4.getDatabase().getLastProcessedDay() != null);

        // admin operations
        AdminController ac = new AdminController(r1);
        {
            Project p = ac.createProject("DB project", "x", d1.findUser("admin"));
            Status s = ac.addStatus("Waiting for Customer", d1.findUser("admin"));
            TaskType ty = ac.addType("DB type", d1.findUser("admin"));
            TeamMember m = ac.createUser("DB User", "dbuser", "d@b.c", "secret1", false, d1.findUser("admin"));
            MySqlTaskRepository r5 = new MySqlTaskRepository(cfg);
            check("project, status, type and user are stored", r5.getDatabase().getProjects().stream().anyMatch(x -> x.getName().equals("DB project"))
                    && r5.getDatabase().getStatuses().stream().anyMatch(x -> x.getName().equals("Waiting for Customer"))
                    && r5.getDatabase().getTaskTypes().stream().anyMatch(x -> x.getName().equals("DB type"))
                    && new AuthService(r5).login("dbuser", "secret1") != null);
            check("custom status keeps its position", r5.getDatabase().getStatuses().get(3).getName().equals("Waiting for Customer"));
            ac.deleteStatus(s, d1.findUser("admin"));
            ac.deleteProject(p, null, d1.findUser("admin"));
            MySqlTaskRepository r6 = new MySqlTaskRepository(cfg);
            check("deleting a status and a project is stored", r6.getDatabase().getStatuses().size() == 3 && r6.getDatabase().getProjects().size() == 3);
        }

        // delete a task: row, children and history are gone
        tcx.deleteTask(d1.findTask(t1.getId()), (TeamMember) d1.findUser("admin"));
        MySqlTaskRepository r7 = new MySqlTaskRepository(cfg);
        check("deleted task is gone from the database", r7.getDatabase().findTask(t1.getId()) == null);
        try (java.sql.Connection c = java.sql.DriverManager.getConnection(cfg.jdbcUrl(), cfg.user, cfg.password);
             java.sql.Statement st = c.createStatement();
             java.sql.ResultSet rs = st.executeQuery("SELECT (SELECT COUNT(*) FROM subtasks WHERE task_id=" + t1.getId() + ") + (SELECT COUNT(*) FROM notes WHERE task_id=" + t1.getId()
                     + ") + (SELECT COUNT(*) FROM history WHERE task_id=" + t1.getId() + ") + (SELECT COUNT(*) FROM task_assignees WHERE task_id=" + t1.getId() + ")")) {
            rs.next();
            check("its subtasks, notes, history and assignees are deleted too (cascade)", rs.getInt(1) == 0);
        }

        System.out.println(failures == 0 ? "\nALL DATABASE TESTS PASSED" : "\n" + failures + " TEST(S) FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }
}
