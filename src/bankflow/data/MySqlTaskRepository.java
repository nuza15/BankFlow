package bankflow.data;

import bankflow.model.*;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Stores BankFlow in a MySQL database (plain JDBC).
 *
 * The application works on an in-memory {@link Database} that is loaded at start-up. {@link #flush()} writes
 * only what changed since the last load/flush (every row, and every task with its subtasks, notes, ... , has a
 * signature), inside one transaction. Ids come from a table, so several clients never create the same id.
 * Press F5 in the app to load changes made by other users.
 */
public class MySqlTaskRepository extends InMemoryTaskRepository {
    private final StorageConfig cfg;
    private Connection conn;
    private Connection idConn;
    private Map<String, Map<Integer, String>> synced = new HashMap<>();
    private Set<Integer> syncedHistory = new HashSet<>();
    private String syncedMeta = "";

    public MySqlTaskRepository(StorageConfig cfg) {
        this.cfg = cfg;
        try {
            ensureDatabase();
            createSchema();
            db = new Database();
            db.setIdSource(this::nextId);
            if (count("SELECT COUNT(*) FROM users") == 0) {
                db.initializeDefaults();
                flush();
            } else {
                loadInto(db);
            }
        } catch (SQLException e) {
            throw new DataAccessException(explain(e), e);
        }
    }

    @Override public String describe() { return cfg.describe(); }

    // ------------------------------------------------------------------ connection
    private Connection open(String url) throws SQLException {
        try {
            return DriverManager.getConnection(url, cfg.user, cfg.password);
        } catch (SQLException e) {
            if (String.valueOf(e.getMessage()).contains("No suitable driver"))
                throw new SQLException("The MySQL JDBC driver was not found. Put mysql-connector-j-*.jar into the lib folder (see README).", e);
            throw e;
        }
    }

    private Connection conn() throws SQLException {
        if (conn == null || conn.isClosed() || !conn.isValid(2)) conn = open(cfg.jdbcUrl());
        return conn;
    }

    private synchronized int nextId() {
        try {
            if (idConn == null || idConn.isClosed() || !idConn.isValid(2)) idConn = open(cfg.jdbcUrl());
            try (Statement st = idConn.createStatement()) {
                st.executeUpdate("UPDATE id_seq SET value = LAST_INSERT_ID(value + 1) WHERE name = 'main'");
                try (ResultSet rs = st.executeQuery("SELECT LAST_INSERT_ID()")) { rs.next(); return rs.getInt(1); }
            }
        } catch (SQLException e) {
            throw new DataAccessException(explain(e), e);
        }
    }

    private void ensureDatabase() {
        if (cfg.url != null) return;
        try (Connection c = open(cfg.serverUrl()); Statement st = c.createStatement()) {
            st.executeUpdate("CREATE DATABASE IF NOT EXISTS `" + cfg.name.replace("`", "") + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        } catch (SQLException e) {
            // no right to create it (or server down): the real connection below reports the problem
        }
    }

    private void createSchema() throws SQLException {
        Connection c = conn();
        try (Statement st = c.createStatement()) {
            for (String ddl : Schema.DDL) st.executeUpdate(ddl);
            st.executeUpdate("INSERT IGNORE INTO id_seq(name, value) VALUES ('main', 0)");
        }
    }

    private int count(String sql) throws SQLException {
        try (Statement st = conn().createStatement(); ResultSet rs = st.executeQuery(sql)) { rs.next(); return rs.getInt(1); }
    }

    private static String explain(SQLException e) {
        String m = e.getMessage() == null ? e.toString() : e.getMessage();
        if (m.length() > 300) m = m.substring(0, 300) + "...";
        return "Database error: " + m;
    }

    // ------------------------------------------------------------------ loading
    @Override public synchronized void reload() {
        try { loadInto(db); } catch (SQLException e) { throw new DataAccessException(explain(e), e); }
    }

    private void loadInto(Database d) throws SQLException {
        Connection c = conn();
        d.clearAll();
        Map<String, Map<Integer, String>> newSynced = new HashMap<>();
        Map<Integer, User> usersById = new HashMap<>();
        Map<Integer, Project> projects = new HashMap<>();
        Map<Integer, TaskType> types = new HashMap<>();
        Map<Integer, Status> statuses = new HashMap<>();
        Map<Integer, Task> tasks = new LinkedHashMap<>();

        try (Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT id, role, full_name, username, email, salt, password_hash, active FROM users ORDER BY id")) {
                while (rs.next()) {
                    int id = rs.getInt(1);
                    User u = "ADMIN".equals(rs.getString(2))
                            ? new Administrator(id, rs.getString(3), rs.getString(4), rs.getString(5), rs.getBytes(6), rs.getString(7), rs.getBoolean(8))
                            : new TeamMember(id, rs.getString(3), rs.getString(4), rs.getString(5), rs.getBytes(6), rs.getString(7), rs.getBoolean(8));
                    usersById.put(id, u); d.getUsers().add(u);
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT id, name, description, archived FROM projects ORDER BY id")) {
                while (rs.next()) {
                    Project p = new Project(rs.getInt(1), rs.getString(2), rs.getString(3));
                    p.setArchived(rs.getBoolean(4));
                    projects.put(p.getId(), p); d.getProjects().add(p);
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT id, name FROM task_types ORDER BY id")) {
                while (rs.next()) { TaskType t = new TaskType(rs.getInt(1), rs.getString(2)); types.put(t.getId(), t); d.getTaskTypes().add(t); }
            }
            try (ResultSet rs = st.executeQuery("SELECT id, name, is_default FROM statuses ORDER BY sort_order, id")) {
                while (rs.next()) { Status s = new Status(rs.getInt(1), rs.getString(2), rs.getBoolean(3)); statuses.put(s.getId(), s); d.getStatuses().add(s); }
            }
            try (ResultSet rs = st.executeQuery("SELECT id, kind, title, description, estimated_minutes, priority, type_id, status_id, project_id, created_by, frequency, interval_n FROM tasks ORDER BY id")) {
                while (rs.next()) {
                    int id = rs.getInt(1);
                    TeamMember creator = (TeamMember) usersById.get(rs.getInt(10));
                    Task t = "RECURRING".equals(rs.getString(2))
                            ? new RecurringTask(id, creator, new RecurrenceRule(Frequency.valueOf(rs.getString(11)), rs.getInt(12)))
                            : new OneTimeTask(id, creator);
                    t.setTitle(rs.getString(3));
                    t.setDescription(rs.getString(4) == null ? "" : rs.getString(4));
                    t.setEstimatedMinutes(rs.getInt(5));
                    t.setPriority(Priority.valueOf(rs.getString(6)));
                    t.setType(types.get(rs.getInt(7)));
                    t.setStatus(statuses.get(rs.getInt(8)));
                    int pid = rs.getInt(9);
                    t.setProject(rs.wasNull() ? null : projects.get(pid));
                    tasks.put(id, t); d.getTasks().add(t);
                }
            }
            Map<Integer, List<TeamMember>> assignees = new HashMap<>();
            try (ResultSet rs = st.executeQuery("SELECT task_id, user_id FROM task_assignees ORDER BY task_id, user_id")) {
                while (rs.next()) assignees.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>()).add((TeamMember) usersById.get(rs.getInt(2)));
            }
            Map<Integer, List<LocalDate>> dates = new HashMap<>();
            Map<Integer, LocalDate> starts = new HashMap<>();
            try (ResultSet rs = st.executeQuery("SELECT task_id, the_date, is_start FROM task_dates ORDER BY task_id, the_date")) {
                while (rs.next()) {
                    int tid = rs.getInt(1); LocalDate day = rs.getObject(2, LocalDate.class);
                    dates.computeIfAbsent(tid, k -> new ArrayList<>()).add(day);
                    if (rs.getBoolean(3)) starts.put(tid, day);
                }
            }
            for (Map.Entry<Integer, Task> e : tasks.entrySet()) {
                int tid = e.getKey(); Task t = e.getValue();
                t.setAssignees(assignees.getOrDefault(tid, List.of()));
                List<LocalDate> list = new ArrayList<>(dates.getOrDefault(tid, List.of()));
                LocalDate start = starts.get(tid);
                if (t.isRecurring() && start != null && list.remove(start)) list.add(0, start);
                t.restoreDates(list);
            }
            try (ResultSet rs = st.executeQuery("SELECT task_id, the_date FROM task_skipped")) {
                while (rs.next()) {
                    Task t = tasks.get(rs.getInt(1));
                    if (t instanceof RecurringTask r) { Set<LocalDate> s = new HashSet<>(r.getSkipped()); s.add(rs.getObject(2, LocalDate.class)); r.restoreSkipped(s); }
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT id, task_id, title, completed FROM subtasks ORDER BY task_id, position, id")) {
                while (rs.next()) {
                    Task t = tasks.get(rs.getInt(2));
                    Subtask s = new Subtask(rs.getInt(1), rs.getString(3));
                    s.setCompleted(rs.getBoolean(4));
                    if (t != null) t.addSubtask(s);
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT id, task_id, author_id, note_text, created_at FROM notes ORDER BY task_id, created_at, id")) {
                while (rs.next()) {
                    Task t = tasks.get(rs.getInt(2));
                    if (t != null) t.addNote(new Note(rs.getInt(1), rs.getString(4), (TeamMember) usersById.get(rs.getInt(3)), rs.getObject(5, LocalDateTime.class)));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT task_id, the_date, status_id FROM occurrences ORDER BY task_id, the_date")) {
                while (rs.next()) {
                    Task t = tasks.get(rs.getInt(1));
                    if (t instanceof RecurringTask r) r.restoreOccurrence(new Occurrence(rs.getObject(2, LocalDate.class), statuses.get(rs.getInt(3))));
                }
            }
            syncedHistory = new HashSet<>();
            try (ResultSet rs = st.executeQuery("SELECT id, task_id, user_id, action, old_value, new_value, created_at FROM history ORDER BY id")) {
                while (rs.next()) {
                    Task t = tasks.get(rs.getInt(2));
                    int uid = rs.getInt(3);
                    User u = rs.wasNull() ? null : usersById.get(uid);
                    if (t != null) d.getHistory().add(new HistoryEntry(rs.getInt(1), t, u, rs.getString(4), rs.getString(5), rs.getString(6), rs.getObject(7, LocalDateTime.class)));
                    syncedHistory.add(rs.getInt(1));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT v FROM meta WHERE k = 'last_processed_day'")) {
                if (rs.next()) d.setLastProcessedDay(LocalDate.parse(rs.getString(1)));
            }
        }
        // remember what is in the database now
        newSynced.put("users", sigMap(d.getUsers(), User::getId, MySqlTaskRepository::userSig));
        newSynced.put("projects", sigMap(d.getProjects(), Project::getId, MySqlTaskRepository::projectSig));
        newSynced.put("task_types", sigMap(d.getTaskTypes(), TaskType::getId, t -> sig(t.getId(), t.getName())));
        Map<Integer, String> st = new HashMap<>();
        for (int i = 0; i < d.getStatuses().size(); i++) { Status s = d.getStatuses().get(i); st.put(s.getId(), statusSig(s, i)); }
        newSynced.put("statuses", st);
        newSynced.put("tasks", sigMap(d.getTasks(), Task::getId, MySqlTaskRepository::taskSig));
        synced = newSynced;
        syncedMeta = metaSig(d);
    }

    private static <T> Map<Integer, String> sigMap(List<T> list, java.util.function.ToIntFunction<T> id, java.util.function.Function<T, String> sig) {
        Map<Integer, String> m = new HashMap<>();
        for (T t : list) m.put(id.applyAsInt(t), sig.apply(t));
        return m;
    }

    // ------------------------------------------------------------------ saving
    @Override public synchronized void flush() {
        try {
            Connection c = conn();
            c.setAutoCommit(false);
            try {
                FlushResult r = doFlush(c);
                c.commit();
                synced = r.synced; syncedHistory = r.history; syncedMeta = r.meta;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException ignored) { }
                throw e;
            } finally {
                try { c.setAutoCommit(true); } catch (SQLException ignored) { }
            }
        } catch (SQLException e) {
            throw new DataAccessException(explain(e), e);
        }
    }

    private record FlushResult(Map<String, Map<Integer, String>> synced, Set<Integer> history, String meta) { }

    private Map<Integer, String> prev(String table) { return synced.getOrDefault(table, Map.of()); }

    private FlushResult doFlush(Connection c) throws SQLException {
        Map<String, Map<Integer, String>> next = new HashMap<>();

        Map<Integer, String> cur = new HashMap<>();
        for (User u : db.getUsers()) {
            String s = userSig(u); cur.put(u.getId(), s);
            if (!s.equals(prev("users").get(u.getId())))
                exec(c, "INSERT INTO users(id, role, full_name, username, email, salt, password_hash, active) VALUES (?,?,?,?,?,?,?,?) "
                        + "ON DUPLICATE KEY UPDATE role=VALUES(role), full_name=VALUES(full_name), username=VALUES(username), email=VALUES(email), "
                        + "salt=VALUES(salt), password_hash=VALUES(password_hash), active=VALUES(active)",
                        u.getId(), u.isAdmin() ? "ADMIN" : "MEMBER", u.getFullName(), u.getUsername(), u.getEmail(), u.getSalt(), u.getPasswordHash(), u.isActive());
        }
        next.put("users", cur);

        cur = new HashMap<>();
        for (Project p : db.getProjects()) {
            String s = projectSig(p); cur.put(p.getId(), s);
            if (!s.equals(prev("projects").get(p.getId())))
                exec(c, "INSERT INTO projects(id, name, description, archived) VALUES (?,?,?,?) ON DUPLICATE KEY UPDATE name=VALUES(name), description=VALUES(description), archived=VALUES(archived)",
                        p.getId(), p.getName(), p.getDescription(), p.isArchived());
        }
        next.put("projects", cur);

        cur = new HashMap<>();
        for (TaskType t : db.getTaskTypes()) {
            String s = sig(t.getId(), t.getName()); cur.put(t.getId(), s);
            if (!s.equals(prev("task_types").get(t.getId())))
                exec(c, "INSERT INTO task_types(id, name) VALUES (?,?) ON DUPLICATE KEY UPDATE name=VALUES(name)", t.getId(), t.getName());
        }
        next.put("task_types", cur);

        cur = new HashMap<>();
        for (int i = 0; i < db.getStatuses().size(); i++) {
            Status s = db.getStatuses().get(i);
            String sg = statusSig(s, i); cur.put(s.getId(), sg);
            if (!sg.equals(prev("statuses").get(s.getId())))
                exec(c, "INSERT INTO statuses(id, name, is_default, sort_order) VALUES (?,?,?,?) ON DUPLICATE KEY UPDATE name=VALUES(name), is_default=VALUES(is_default), sort_order=VALUES(sort_order)",
                        s.getId(), s.getName(), s.isDefaultStatus(), i);
        }
        next.put("statuses", cur);

        cur = new HashMap<>();
        for (Task t : db.getTasks()) {
            String s = taskSig(t); cur.put(t.getId(), s);
            if (!s.equals(prev("tasks").get(t.getId()))) writeTask(c, t);
        }
        next.put("tasks", cur);

        Set<Integer> hist = new HashSet<>();
        for (HistoryEntry h : db.getHistory()) {
            hist.add(h.getId());
            if (!syncedHistory.contains(h.getId()))
                exec(c, "INSERT IGNORE INTO history(id, task_id, user_id, action, old_value, new_value, created_at) VALUES (?,?,?,?,?,?,?)",
                        h.getId(), h.getTask().getId(), h.getUser() == null ? null : h.getUser().getId(), h.getAction(), h.getOldValue(), h.getNewValue(), h.getTimestamp());
        }

        // deletions: children first, then the things they referenced
        deleteMissing(c, "tasks", prev("tasks"), cur = next.get("tasks"));
        deleteMissing(c, "statuses", prev("statuses"), next.get("statuses"));
        deleteMissing(c, "task_types", prev("task_types"), next.get("task_types"));
        deleteMissing(c, "projects", prev("projects"), next.get("projects"));
        deleteMissing(c, "users", prev("users"), next.get("users"));

        String meta = metaSig(db);
        if (!meta.equals(syncedMeta) && db.getLastProcessedDay() != null)
            exec(c, "INSERT INTO meta(k, v) VALUES ('last_processed_day', ?) ON DUPLICATE KEY UPDATE v=VALUES(v)", db.getLastProcessedDay().toString());
        return new FlushResult(next, hist, meta);
    }

    private void deleteMissing(Connection c, String table, Map<Integer, String> before, Map<Integer, String> now) throws SQLException {
        for (Integer id : before.keySet())
            if (!now.containsKey(id)) exec(c, "DELETE FROM " + table + " WHERE id = ?", id);
    }

    private void writeTask(Connection c, Task t) throws SQLException {
        RecurringTask rt = t instanceof RecurringTask r ? r : null;
        exec(c, "INSERT INTO tasks(id, kind, title, description, estimated_minutes, priority, type_id, status_id, project_id, created_by, frequency, interval_n) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE kind=VALUES(kind), title=VALUES(title), description=VALUES(description), "
                + "estimated_minutes=VALUES(estimated_minutes), priority=VALUES(priority), type_id=VALUES(type_id), status_id=VALUES(status_id), "
                + "project_id=VALUES(project_id), created_by=VALUES(created_by), frequency=VALUES(frequency), interval_n=VALUES(interval_n)",
                t.getId(), rt == null ? "ONE_TIME" : "RECURRING", t.getTitle(), t.getDescription(), t.getEstimatedMinutes(), t.getPriority().name(),
                t.getType().getId(), t.getStatus().getId(), t.getProject() == null ? null : t.getProject().getId(), t.getCreatedBy().getId(),
                rt == null ? null : rt.getRule().getFrequency().name(), rt == null ? null : rt.getRule().getInterval());
        for (String child : new String[]{"task_assignees", "task_dates", "task_skipped", "subtasks", "notes", "occurrences"})
            exec(c, "DELETE FROM " + child + " WHERE task_id = ?", t.getId());
        for (TeamMember m : t.getAssignees()) exec(c, "INSERT INTO task_assignees(task_id, user_id) VALUES (?,?)", t.getId(), m.getId());
        List<LocalDate> dates = t.getDates();
        for (int i = 0; i < dates.size(); i++)
            exec(c, "INSERT INTO task_dates(task_id, the_date, is_start) VALUES (?,?,?)", t.getId(), dates.get(i), rt != null && i == 0);
        if (rt != null) {
            for (LocalDate d : rt.getSkipped()) exec(c, "INSERT INTO task_skipped(task_id, the_date) VALUES (?,?)", t.getId(), d);
            for (Occurrence o : rt.getOccurrences())
                exec(c, "INSERT INTO occurrences(task_id, the_date, status_id) VALUES (?,?,?) ON DUPLICATE KEY UPDATE status_id=VALUES(status_id)", t.getId(), o.getDate(), o.getStatus().getId());
        }
        List<Subtask> subs = t.getSubtasks();
        for (int i = 0; i < subs.size(); i++)
            exec(c, "INSERT INTO subtasks(id, task_id, title, completed, position) VALUES (?,?,?,?,?)", subs.get(i).getId(), t.getId(), subs.get(i).getTitle(), subs.get(i).isCompleted(), i);
        for (Note n : t.getNotes())
            exec(c, "INSERT INTO notes(id, task_id, author_id, note_text, created_at) VALUES (?,?,?,?,?)", n.getId(), t.getId(), n.getAuthor().getId(), n.getText(), n.getCreatedAt());
    }

    private static void exec(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            ps.executeUpdate();
        }
    }

    // ------------------------------------------------------------------ signatures (what "changed" means)
    private static String sig(Object... values) {
        StringBuilder sb = new StringBuilder();
        for (Object v : values) sb.append(v instanceof byte[] b ? Base64.getEncoder().encodeToString(b) : String.valueOf(v)).append('\u0001');
        return sb.toString();
    }

    private static String userSig(User u) { return sig(u.getId(), u.isAdmin(), u.getFullName(), u.getUsername(), u.getEmail(), u.getSalt(), u.getPasswordHash(), u.isActive()); }
    private static String projectSig(Project p) { return sig(p.getId(), p.getName(), p.getDescription(), p.isArchived()); }
    private static String statusSig(Status s, int order) { return sig(s.getId(), s.getName(), s.isDefaultStatus(), order); }
    private static String metaSig(Database d) { return String.valueOf(d.getLastProcessedDay()); }

    private static String taskSig(Task t) {
        StringBuilder sb = new StringBuilder(sig(t.getId(), t.isRecurring(), t.getTitle(), t.getDescription(), t.getEstimatedMinutes(), t.getPriority(),
                t.getType() == null ? null : t.getType().getId(), t.getStatus() == null ? null : t.getStatus().getId(),
                t.getProject() == null ? null : t.getProject().getId(), t.getCreatedBy().getId(), t.getDates()));
        List<Integer> as = new ArrayList<>();
        for (TeamMember m : t.getAssignees()) as.add(m.getId());
        Collections.sort(as);
        sb.append(as).append('\u0002');
        for (Subtask s : t.getSubtasks()) sb.append(sig(s.getId(), s.getTitle(), s.isCompleted()));
        sb.append('\u0002');
        for (Note n : t.getNotes()) sb.append(sig(n.getId(), n.getText(), n.getAuthor().getId(), n.getCreatedAt()));
        if (t instanceof RecurringTask r) {
            sb.append('\u0002').append(r.getRule().getFrequency()).append(r.getRule().getInterval());
            sb.append(new TreeSet<>(r.getSkipped()));
            List<Occurrence> os = new ArrayList<>(r.getOccurrences());
            os.sort(Comparator.comparing(Occurrence::getDate));
            for (Occurrence o : os) sb.append(sig(o.getDate(), o.getStatus().getId()));
        }
        return sb.toString();
    }
}
