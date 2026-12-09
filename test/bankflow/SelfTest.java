package bankflow;

import bankflow.data.*;
import bankflow.model.*;
import bankflow.service.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.List;

/** Console tests of the business rules (no test framework needed). Run: see README. */
public class SelfTest {
    static int failures = 0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (!ok) failures++;
    }

    static TaskRequest req(String title, Priority p, LocalDate date, RecurrenceRule rule, Database db) {
        TaskRequest r = new TaskRequest();
        r.setTitle(title); r.setType(db.getTaskTypes().get(0)); r.setPriority(p);
        r.setDates(new java.util.ArrayList<>(List.of(date))); r.setRule(rule);
        return r;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("bankflow-test");
        FileTaskRepository repo = new FileTaskRepository(dir.resolve("t.dat"));
        Database db = repo.getDatabase();
        TaskController tc = new TaskController(repo);
        SchedulerService sched = new SchedulerService(repo, tc);
        Administrator admin = (Administrator) db.findUser("admin");
        TeamMember emily = (TeamMember) db.findUser("emily");
        TeamMember james = (TeamMember) db.findUser("james");
        LocalDate today = LocalDate.now();

        // --- priority escalation
        check("Low -> Medium", Priority.LOW.next() == Priority.MEDIUM);
        check("Medium -> High", Priority.MEDIUM.next() == Priority.HIGH);
        check("High stays High", Priority.HIGH.next() == Priority.HIGH);

        // --- end of day rule for non-recurring tasks
        Task low = tc.createTask(req("low", Priority.LOW, today, null, db), admin);
        Task high = tc.createTask(req("high", Priority.HIGH, today, null, db), admin);
        Task done = tc.createTask(req("done", Priority.LOW, today, null, db), admin);
        tc.changeStatus(done, today, db.completed(), admin);
        int before = db.getTasks().size();
        int moved = sched.runEndOfDay(today);
        check("unfinished tasks are rescheduled to the next day", low.occursOn(today.plusDays(1)) && !low.occursOn(today));
        check("priority raised by one level", low.getPriority() == Priority.MEDIUM);
        check("High stays High but is rescheduled", high.getPriority() == Priority.HIGH && high.occursOn(today.plusDays(1)));
        check("completed task is untouched", done.occursOn(today) && done.getPriority() == Priority.LOW);
        check("task count unchanged", db.getTasks().size() == before);
        check("history records the automatic change", tc.historyOf(low).stream().anyMatch(h -> h.getUser() == null));

        // --- recurring tasks keep one status per occurrence
        RecurringTask daily = (RecurringTask) tc.createTask(req("daily", Priority.MEDIUM, today, new RecurrenceRule(Frequency.DAILY, 1), db), admin);
        sched.runEndOfDay(today);
        check("missed occurrence stays incomplete", daily.getStatusOn(today, db.todo()).equals(db.todo()));
        check("recurring task is not moved or escalated", daily.occursOn(today) && daily.occursOn(today.plusDays(1)) && daily.getPriority() == Priority.MEDIUM);
        tc.changeStatus(daily, today.plusDays(1), db.completed(), admin);
        check("completing one occurrence does not affect another",
                daily.getStatusOn(today.plusDays(1), db.todo()).equals(db.completed()) && daily.getStatusOn(today.plusDays(2), db.todo()).equals(db.todo()));

        // --- weekly / monthly rules
        RecurrenceRule weekly = new RecurrenceRule(Frequency.WEEKLY, 1);
        check("weekly rule", weekly.matches(today, today.plusDays(14)) && !weekly.matches(today, today.plusDays(3)));
        RecurrenceRule monthly = new RecurrenceRule(Frequency.MONTHLY, 1);
        check("monthly rule clamps to end of month", monthly.matches(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28)));

        // --- calendar rescheduling of one occurrence vs the series
        RecurringTask series = (RecurringTask) tc.createTask(req("series", Priority.LOW, today, new RecurrenceRule(Frequency.DAILY, 1), db), admin);
        tc.reschedule(series, today.plusDays(2), today.plusDays(10), true, admin);
        check("occurrence-only move skips the old day", !series.occursOn(today.plusDays(2)) && series.occursOn(today.plusDays(10)) && series.occursOn(today.plusDays(3)));
        tc.reschedule(series, today, today.plusDays(1), false, admin);
        check("series move shifts the start", series.getStart().equals(today.plusDays(1)) && !series.occursOn(today));

        // --- catch-up after the app was closed for several days
        Task old = tc.createTask(req("old", Priority.LOW, today.minusDays(3), null, db), admin);
        db.setLastProcessedDay(today.minusDays(4));
        int n = sched.catchUp(today);
        check("catch-up escalates once per missed day", old.getPriority() == Priority.HIGH && old.occursOn(today));
        check("catch-up is idempotent", sched.catchUp(today) == 0 && old.occursOn(today));

        // --- permissions
        Task lukas = tc.createTask(req("lukas", Priority.LOW, today, null, db), james);
        boolean denied = false;
        try { tc.changeStatus(lukas, today, db.completed(), emily); } catch (SecurityException e) { denied = true; }
        check("member cannot change someone else's task", denied);
        tc.changeStatus(lukas, today, db.inProgress(), admin);
        check("administrator can manage every task", lukas.getStatus().equals(db.inProgress()));

        // --- validation
        boolean invalid = false;
        TaskRequest bad = req("", Priority.LOW, today, null, db);
        try { tc.createTask(bad, admin); } catch (IllegalArgumentException e) { invalid = true; }
        check("empty title is rejected", invalid);

        // --- filter
        TaskFilter f = new TaskFilter();
        f.setPriority(Priority.HIGH);
        check("priority filter", tc.search(f).stream().allMatch(t -> t.getPriority() == Priority.HIGH));
        f = new TaskFilter(); f.setKeyword("kyc"); f.setCurrentUser(emily); f.setOnlyMine(true);
        check("keyword + my tasks filter", tc.search(f).stream().allMatch(t -> t.getAssignees().contains(emily)) && !tc.search(f).isEmpty());

        // --- "Done" hides a finished task; the filter can bring it back
        Task kyc = tc.search(new TaskFilter()).stream().filter(t -> t.getTitle().startsWith("Verify KYC")).findFirst().orElseThrow();
        LocalDate kycDay = kyc.getNextDate(today);
        TaskFilter hide = new TaskFilter(); hide.setHideCompleted(true);
        check("task is listed before it is done", tc.tasksOn(kycDay, hide).contains(kyc));
        boolean blocked = false;
        try { tc.markDone(kyc, kycDay, james); } catch (SecurityException ex) { blocked = true; }
        check("a member cannot finish someone else's task", blocked);
        tc.markDone(kyc, kycDay, emily);
        check("done task has status Completed", kyc.getStatusOn(kycDay, db.todo()).equals(db.completed()));
        check("done task disappears from the board and backlog", !tc.tasksOn(kycDay, hide).contains(kyc) && !tc.search(hide).contains(kyc));
        check("done task is still there when completed are shown", tc.tasksOn(kycDay, new TaskFilter()).contains(kyc) && tc.search(new TaskFilter()).contains(kyc));
        TaskFilter onlyEmily = new TaskFilter(); onlyEmily.setOnlyMine(true); onlyEmily.setCurrentUser(emily);
        check("my tasks only contains tasks assigned to me", tc.search(onlyEmily).stream().allMatch(t -> t.getAssignees().contains(emily)));

        // --- Agile: sprints, burndown, velocity
        Sprint sp = Sprint.of(today);
        check("sprint contains today and lasts 14 days", sp.contains(today) && sp.start().plusDays(13).equals(sp.end()));
        check("sprints follow each other without gaps", sp.next().start().equals(sp.end().plusDays(1)) && sp.previous().end().equals(sp.start().minusDays(1)));
        var burn = Analytics.burndown(db, sp, today);
        check("burndown has one point per sprint day and ends at zero", burn.size() == 14 && burn.get(13).ideal() < 0.001);
        boolean falling = true; double prev = Double.MAX_VALUE;
        for (var bp : burn) if (bp.actual() != null) { if (bp.actual() > prev + 1e-9) falling = false; prev = bp.actual(); }
        check("burndown never goes up", falling);
        check("velocity covers the requested sprints", Analytics.velocity(db, sp, 6).size() == 6);

        // --- Advanced programming: generics, observer, command pattern
        var perType = Analytics.countBy(db.getTasks(), t -> String.valueOf(t.getType()));
        check("generic countBy adds up to all tasks", perType.values().stream().mapToLong(Long::longValue).sum() == db.getTasks().size());
        var perProject = Analytics.sumBy(db.getTasks(), t -> String.valueOf(t.getProject()), Task::getEstimatedMinutes);
        check("generic sumBy adds up all minutes", perProject.values().stream().mapToInt(Integer::intValue).sum() == db.getTasks().stream().mapToInt(Task::getEstimatedMinutes).sum());
        java.util.List<String> seen = new java.util.ArrayList<>();
        Runnable stop = tc.events().subscribe(TaskEvent.StatusChanged.class, e -> seen.add(e.to().getName()));
        UndoManager undo = new UndoManager();
        Task qa = tc.search(new TaskFilter()).stream().filter(t -> t.getTitle().startsWith("Update customer address")).findFirst().orElseThrow();
        LocalDate qaDay = qa.getNextDate(today);
        Status qaOld = qa.getStatusOn(qaDay, db.todo());
        undo.run(new ChangeStatusCommand(tc, qa, qaDay, qaOld, db.inProgress(), admin));
        check("command changes the status", qa.getStatusOn(qaDay, db.todo()).equals(db.inProgress()));
        check("observer was notified", seen.equals(List.of("In Progress")));
        undo.undo();
        check("undo restores the old status", qa.getStatusOn(qaDay, db.todo()).equals(qaOld));
        undo.redo();
        check("redo applies it again", qa.getStatusOn(qaDay, db.todo()).equals(db.inProgress()));
        undo.undo();
        int heard = seen.size();
        stop.run();
        tc.changeStatus(qa, qaDay, db.completed(), admin);
        check("unsubscribed listener hears nothing more", seen.size() == heard);
        tc.changeStatus(qa, qaDay, db.todo(), admin);
        check("a task that was completed and re-opened is not counted as finished", Analytics.completions(db).stream().noneMatch(c -> c.task().equals(qa)));

        // --- Data visualisation: export strategies (run on a background thread)
        var rows = bankflow.service.export.ExportService.snapshot(db, today);
        check("snapshot has one row per task", rows.size() == db.getTasks().size());
        for (var ex : bankflow.service.export.ExportService.EXPORTERS) {
            Path out = dir.resolve("export." + ex.extension());
            bankflow.service.export.ExportService.exportAsync(rows, ex, out).get(10, java.util.concurrent.TimeUnit.SECONDS);
            check("export as " + ex.name() + " writes the file", Files.size(out) > 100);
        }
        String csv = Files.readString(dir.resolve("export.csv"));
        check("CSV has a header and a line per task", csv.lines().count() == rows.size() + 1);
        String json = Files.readString(dir.resolve("export.json"));
        check("JSON escapes quotes", json.startsWith("[") && !json.contains("\"\"\""));
        boolean failed = false;
        try { bankflow.service.export.ExportService.exportAsync(rows, bankflow.service.export.ExportService.EXPORTERS.get(0), dir.resolve("no/such/folder/x.csv")).get(); }
        catch (java.util.concurrent.ExecutionException ex) { failed = ex.getCause() instanceof bankflow.service.export.ExportException; }
        check("a failed export reports an ExportException", failed);

        // --- authentication and persistence
        AuthService auth = new AuthService(repo);
        check("login ok", auth.login("admin", "admin123") != null);
        check("login wrong password", auth.login("admin", "nope") == null);
        TeamMember pending = auth.register("New Person", "newp", "n@x.y", "secret1");
        check("new account is inactive until approved", auth.login("newp", "secret1") == null);
        new AdminController(repo).setActive(pending, true, admin);
        check("approved account can log in", auth.login("newp", "secret1") != null);
        FileTaskRepository reloaded = new FileTaskRepository(dir.resolve("t.dat"));
        check("data survives a restart", reloaded.getDatabase().getTasks().size() == db.getTasks().size()
                && reloaded.getDatabase().findUser("newp") != null);

        System.out.println(failures == 0 ? "\nALL TESTS PASSED" : "\n" + failures + " TEST(S) FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }
}
