package bankflow.api;

import bankflow.data.*;
import bankflow.model.*;
import bankflow.service.*;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * REST API for the web and mobile apps (JSON over HTTP, JDK only). It uses exactly the same services as the desktop app,
 * so permissions, the audit trail and the end-of-day rescheduling behave identically. See docs/API.md.
 *
 * Start it with:  java -cp bankflow.jar bankflow.api.ApiServer [port]
 */
public final class ApiServer {
    /** A failure that becomes an HTTP error answer: {"error": "message"}. */
    static final class ApiError extends RuntimeException {
        final int status;
        ApiError(int status, String message) { super(message); this.status = status; }
    }

    private record Session(int userId, Instant expires) { }

    private static final long SESSION_HOURS = 12;

    private final TaskRepository repository;
    private final Database db;
    private final TaskController tasks;
    private final AdminController admin;
    private final AuthService auth;
    private final SchedulerService scheduler;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    /** One request at a time: the in-memory database is shared and the services are not written for parallel use. */
    private final Object lock = new Object();
    private HttpServer http;
    private ScheduledExecutorService daily;

    public ApiServer(TaskRepository repository) {
        this.repository = repository;
        this.db = repository.getDatabase();
        this.tasks = new TaskController(repository);
        this.admin = new AdminController(repository);
        this.auth = new AuthService(repository);
        this.scheduler = new SchedulerService(repository, tasks);
    }

    // ------------------------------------------------------------------ start-up
    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Integer.getInteger("port", 8080);
        ApiServer s = new ApiServer(openStorage());
        s.start(port);
        System.out.println("BankFlow API listening on http://localhost:" + port + "/api  (data: " + s.repository.describe() + ")");
        System.out.println("Demo login: POST /api/login {\"username\":\"admin\",\"password\":\"admin123\"}");
    }

    private static TaskRepository openStorage() {
        StorageConfig cfg = StorageConfig.load();
        if (cfg != null && cfg.mysql) return new MySqlTaskRepository(cfg);
        Path file = System.getProperty("bankflow.data") != null ? Paths.get(System.getProperty("bankflow.data")) : FileTaskRepository.defaultFile();
        return new FileTaskRepository(file);
    }

    /** Starts listening. Port 0 picks a free port (used by the tests). */
    public int start(int port) throws IOException {
        synchronized (lock) { scheduler.catchUp(LocalDate.now()); }
        http = HttpServer.create(new InetSocketAddress(port), 0);
        http.createContext("/api", this::handle);
        http.setExecutor(Executors.newFixedThreadPool(8));
        http.start();
        // end-of-day rescheduling for a server that stays up over midnight
        daily = Executors.newSingleThreadScheduledExecutor(r -> { Thread t = new Thread(r, "bankflow-daily"); t.setDaemon(true); return t; });
        daily.scheduleWithFixedDelay(() -> {
            try { synchronized (lock) { repository.reload(); scheduler.catchUp(LocalDate.now()); } } catch (RuntimeException ignored) { }
        }, 10, 10, TimeUnit.MINUTES);
        return http.getAddress().getPort();
    }

    public void stop() {
        if (http != null) http.stop(0);
        if (daily != null) daily.shutdownNow();
    }

    // ------------------------------------------------------------------ HTTP plumbing
    private void handle(HttpExchange ex) throws IOException {
        int status = 200;
        Object body;
        try {
            ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            ex.getResponseHeaders().add("Access-Control-Allow-Headers", "Authorization, Content-Type");
            ex.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            String method = ex.getRequestMethod();
            if (method.equals("OPTIONS")) { ex.sendResponseHeaders(204, -1); ex.close(); return; }
            String path = ex.getRequestURI().getPath();
            List<String> seg = new ArrayList<>();
            for (String p : path.replaceFirst("^/api/?", "").split("/")) if (!p.isEmpty()) seg.add(p);
            Map<String, String> query = query(ex.getRequestURI().getRawQuery());
            Map<String, Object> in = Collections.emptyMap();
            if (method.equals("POST") || method.equals("PUT")) in = readBody(ex.getRequestBody());
            synchronized (lock) {
                if (!(seg.size() == 1 && seg.get(0).equals("health"))) repository.reload();
                Object[] r = route(method, seg, query, in, ex);
                status = (Integer) r[0];
                body = r[1];
            }
        } catch (ApiError e) {
            status = e.status; body = error(e.getMessage());
        } catch (SecurityException e) {
            status = 403; body = error(e.getMessage());
        } catch (IllegalArgumentException | IllegalStateException | DateTimeParseException | ClassCastException e) {
            status = 400; body = error(e instanceof DateTimeParseException ? "Dates must look like 2026-12-31." : e.getMessage());
        } catch (DataAccessException e) {
            status = 503; body = error(e.getMessage());
        } catch (RuntimeException e) {
            status = 500; body = error("Server error: " + e);
        }
        byte[] bytes = Json.write(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    private static Map<String, Object> error(String message) { return map("error", message == null ? "Request failed." : message); }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> readBody(InputStream in) throws IOException {
        String text = new String(in.readNBytes(1_000_000), StandardCharsets.UTF_8).trim();
        if (text.isEmpty()) return new LinkedHashMap<>();
        Object o = Json.parse(text);
        if (!(o instanceof Map)) throw new ApiError(400, "The request body must be a JSON object.");
        return (Map<String, Object>) o;
    }

    private static Map<String, String> query(String raw) {
        Map<String, String> q = new HashMap<>();
        if (raw == null) return q;
        for (String part : raw.split("&")) {
            int k = part.indexOf('=');
            String name = k < 0 ? part : part.substring(0, k), val = k < 0 ? "" : part.substring(k + 1);
            q.put(java.net.URLDecoder.decode(name, StandardCharsets.UTF_8), java.net.URLDecoder.decode(val, StandardCharsets.UTF_8));
        }
        return q;
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int k = 0; k < kv.length; k += 2) m.put((String) kv[k], kv[k + 1]);
        return m;
    }

    private static Object[] ok(Object body) { return new Object[]{200, body}; }
    private static Object[] created(Object body) { return new Object[]{201, body}; }

    // ------------------------------------------------------------------ routing
    private Object[] route(String method, List<String> seg, Map<String, String> q, Map<String, Object> in, HttpExchange ex) {
        if (seg.isEmpty()) throw new ApiError(404, "BankFlow API. See docs/API.md. Try GET /api/health");
        String r = seg.get(0);
        // public endpoints
        if (r.equals("health") && method.equals("GET")) return ok(map("status", "ok", "storage", repository.describe(), "time", java.time.LocalDateTime.now().withNano(0)));
        if (r.equals("login") && method.equals("POST")) return ok(login(in));
        if (r.equals("register") && method.equals("POST")) {
            TeamMember m = auth.register(str(in, "fullName"), str(in, "username"), str(in, "email"), str(in, "password"));
            return created(map("user", userJson(m), "message", "Account created. An administrator must approve it before you can log in."));
        }
        TeamMember me = authenticate(ex);
        switch (r) {
            case "me": if (method.equals("GET")) return ok(userJson(me)); break;
            case "logout": if (method.equals("POST")) { sessions.remove(token(ex)); return ok(map("ok", true)); } break;
            case "meta": if (method.equals("GET")) return ok(meta()); break;
            case "tasks": return taskRoutes(method, seg, q, in, me);
            case "sprint": if (method.equals("GET")) return ok(sprint(q)); break;
            case "projects": case "users": case "types": case "statuses": return adminRoutes(r, method, seg, in, me);
            default: break;
        }
        throw new ApiError(404, "No such endpoint: " + method + " /api/" + String.join("/", seg));
    }

    // ------------------------------------------------------------------ auth
    private Map<String, Object> login(Map<String, Object> in) {
        String username = str(in, "username"), password = str(in, "password");
        User u = auth.login(username, password);
        if (u == null) {
            User any = db.findUser(username == null ? "" : username.trim());
            if (any != null && !any.isActive() && any.authenticateIgnoringState(password == null ? "" : password))
                throw new ApiError(403, "Your account is waiting for approval by an administrator.");
            throw new ApiError(401, "Wrong username or password.");
        }
        byte[] b = new byte[24];
        random.nextBytes(b);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
        sessions.put(token, new Session(u.getId(), Instant.now().plusSeconds(SESSION_HOURS * 3600)));
        return map("token", token, "expiresInHours", SESSION_HOURS, "user", userJson(u));
    }

    private static String token(HttpExchange ex) {
        String h = ex.getRequestHeaders().getFirst("Authorization");
        return h != null && h.regionMatches(true, 0, "Bearer ", 0, 7) ? h.substring(7).trim() : null;
    }

    private TeamMember authenticate(HttpExchange ex) {
        String t = token(ex);
        Session s = t == null ? null : sessions.get(t);
        if (s == null || s.expires().isBefore(Instant.now())) {
            if (t != null) sessions.remove(t);
            throw new ApiError(401, "Log in first: send the header  Authorization: Bearer <token>.");
        }
        for (User u : db.getUsers())
            if (u.getId() == s.userId() && u instanceof TeamMember m && m.isActive()) return m;
        sessions.remove(t);
        throw new ApiError(401, "This account no longer exists or was deactivated.");
    }

    // ------------------------------------------------------------------ tasks
    private Object[] taskRoutes(String method, List<String> seg, Map<String, String> q, Map<String, Object> in, TeamMember me) {
        if (seg.size() == 1) {
            if (method.equals("GET")) return ok(listTasks(q, me));
            if (method.equals("POST")) {
                Task t = tasks.createTask(requestFrom(in, null), me);
                return created(taskJson(t, null));
            }
            throw new ApiError(405, "Use GET or POST on /api/tasks.");
        }
        Task t = db.findTask(intOf(seg.get(1)));
        if (t == null) throw new ApiError(404, "Task " + seg.get(1) + " does not exist.");
        if (seg.size() == 2) {
            switch (method) {
                case "GET": return ok(taskDetail(t));
                case "PUT": tasks.updateTask(t, requestFrom(in, t), me); return ok(taskDetail(t));
                case "DELETE": tasks.deleteTask(t, me); return ok(map("ok", true));
                default: throw new ApiError(405, "Use GET, PUT or DELETE on /api/tasks/{id}.");
            }
        }
        String action = seg.get(2);
        LocalDate day = in.get("date") == null ? LocalDate.now() : LocalDate.parse(str(in, "date"));
        if (method.equals("GET") && action.equals("history")) return ok(history(t));
        if (!method.equals("POST")) throw new ApiError(405, "Use POST for /api/tasks/{id}/" + action + ".");
        switch (action) {
            case "status": {
                Status s = findStatus(in.get("status"));
                tasks.changeStatus(t, day, s, me);
                return ok(taskJson(t, day));
            }
            case "done": tasks.markDone(t, day, me); return ok(taskJson(t, day));
            case "reschedule": {
                LocalDate from = LocalDate.parse(str(in, "from")), to = LocalDate.parse(str(in, "to"));
                tasks.reschedule(t, from, to, Boolean.TRUE.equals(in.get("occurrenceOnly")), me);
                return ok(taskDetail(t));
            }
            case "notes": tasks.addNote(t, str(in, "text"), me); return created(taskDetail(t));
            default: throw new ApiError(404, "No such action: " + action);
        }
    }

    private Object listTasks(Map<String, String> q, TeamMember me) {
        TaskFilter f = new TaskFilter();
        f.setKeyword(q.get("q"));
        f.setCurrentUser(me);
        f.setOnlyMine("true".equalsIgnoreCase(q.get("mine")));
        f.setHideCompleted("true".equalsIgnoreCase(q.get("hideCompleted")));
        if (q.get("project") != null) f.setProject(find(db.getProjects(), Project::getId, q.get("project"), "project"));
        if (q.get("type") != null) f.setType(find(db.getTaskTypes(), TaskType::getId, q.get("type"), "task type"));
        if (q.get("priority") != null) f.setPriority(Priority.valueOf(q.get("priority").toUpperCase(Locale.ROOT)));
        if (q.get("assignee") != null) {
            User u = find(db.getUsers(), User::getId, q.get("assignee"), "user");
            if (u instanceof TeamMember m) f.setAssignee(m);
        }
        LocalDate day = q.get("date") == null ? null : LocalDate.parse(q.get("date"));
        List<Task> list = day == null ? tasks.search(f) : tasks.tasksOn(day, f);
        List<Object> out = new ArrayList<>();
        for (Task t : list) out.add(taskJson(t, day));
        return map("count", out.size(), "date", day, "tasks", out);
    }

    private Map<String, Object> taskJson(Task t, LocalDate day) {
        LocalDate today = LocalDate.now();
        Status st = day != null ? t.getStatusOn(day, db.todo()) : t.getStatus();
        Map<String, Object> m = map(
                "id", t.getId(), "title", t.getTitle(), "description", t.getDescription(),
                "type", t.getType() == null ? null : map("id", t.getType().getId(), "name", t.getType().getName()),
                "project", t.getProject() == null ? null : map("id", t.getProject().getId(), "name", t.getProject().getName()),
                "priority", t.getPriority().name(),
                "status", map("id", st.getId(), "name", st.getName()),
                "statusDate", day,
                "estimatedMinutes", t.getEstimatedMinutes(),
                "recurring", t.isRecurring(),
                "dates", t.getDates(),
                "nextDate", t.getNextDate(today),
                "assignees", userList(t.getAssignees()),
                "createdBy", t.getCreatedBy().getId(),
                "subtaskProgress", t.subtaskProgress());
        if (t instanceof RecurringTask r) m.put("recurrence", map("frequency", r.getRule().getFrequency().name(), "interval", r.getRule().getInterval()));
        return m;
    }

    private Map<String, Object> taskDetail(Task t) {
        Map<String, Object> m = taskJson(t, null);
        List<Object> subs = new ArrayList<>();
        for (Subtask s : t.getSubtasks()) subs.add(map("id", s.getId(), "title", s.getTitle(), "completed", s.isCompleted()));
        List<Object> notes = new ArrayList<>();
        for (Note n : t.getNotes()) notes.add(map("id", n.getId(), "text", n.getText(), "author", n.getAuthor().getFullName(), "createdAt", n.getCreatedAt()));
        m.put("subtasks", subs);
        m.put("notes", notes);
        if (t instanceof RecurringTask r) {
            List<Object> occ = new ArrayList<>();
            for (Occurrence o : r.getOccurrences()) occ.add(map("date", o.getDate(), "status", o.getStatus().getName()));
            m.put("occurrences", occ);
        }
        return m;
    }

    private Object history(Task t) {
        List<Object> out = new ArrayList<>();
        for (HistoryEntry h : tasks.historyOf(t))
            out.add(map("id", h.getId(), "time", h.getTimestamp(), "user", h.getUserName(), "action", h.getAction(), "from", h.getOldValue(), "to", h.getNewValue()));
        return map("taskId", t.getId(), "history", out);
    }

    /** Builds the task form data. For an update, fields that are missing keep the task's current value. */
    private TaskRequest requestFrom(Map<String, Object> in, Task old) {
        TaskRequest r = new TaskRequest();
        if (old != null) {
            r.setTitle(old.getTitle()); r.setDescription(old.getDescription()); r.setType(old.getType()); r.setPriority(old.getPriority());
            r.setEstimatedMinutes(old.getEstimatedMinutes()); r.setDates(new ArrayList<>(old.getDates())); r.setProject(old.getProject());
            r.setAssignees(new ArrayList<>(old.getAssignees()));
            r.setSubtasks(new ArrayList<>(old.getSubtasks()));
            r.setStatus(old.getStatus());
            if (old instanceof RecurringTask rt) r.setRule(rt.getRule());
        }
        if (in.containsKey("title")) r.setTitle(str(in, "title"));
        if (in.containsKey("description")) r.setDescription(str(in, "description"));
        if (in.containsKey("typeId")) r.setType(find(db.getTaskTypes(), TaskType::getId, String.valueOf(in.get("typeId")), "task type"));
        if (in.containsKey("priority")) r.setPriority(Priority.valueOf(str(in, "priority").toUpperCase(Locale.ROOT)));
        if (in.containsKey("estimatedMinutes")) r.setEstimatedMinutes(intOf(in.get("estimatedMinutes")));
        if (in.containsKey("projectId")) r.setProject(in.get("projectId") == null ? null : find(db.getProjects(), Project::getId, String.valueOf(in.get("projectId")), "project"));
        if (in.containsKey("dates")) {
            List<LocalDate> ds = new ArrayList<>();
            for (Object o : list(in, "dates")) ds.add(LocalDate.parse(String.valueOf(o)));
            r.setDates(ds);
        }
        if (in.containsKey("assigneeIds")) {
            List<TeamMember> as = new ArrayList<>();
            for (Object o : list(in, "assigneeIds")) {
                User u = find(db.getUsers(), User::getId, String.valueOf(o), "user");
                if (u instanceof TeamMember m) as.add(m);
            }
            r.setAssignees(as);
        }
        if (in.containsKey("recurrence") && old == null) {
            Object rc = in.get("recurrence");
            if (rc instanceof Map<?, ?> rm) {
                Object freq = rm.get("frequency"), iv = rm.get("interval");
                r.setRule(new RecurrenceRule(Frequency.valueOf(String.valueOf(freq).toUpperCase(Locale.ROOT)), iv == null ? 1 : intOf(iv)));
            }
        }
        if (in.containsKey("recurrence") && old instanceof RecurringTask && in.get("recurrence") instanceof Map<?, ?> rm) {
            Object iv = rm.get("interval");
            r.setRule(new RecurrenceRule(Frequency.valueOf(String.valueOf(rm.get("frequency")).toUpperCase(Locale.ROOT)), iv == null ? 1 : intOf(iv)));
        }
        if (in.containsKey("subtasks")) {
            List<Subtask> subs = new ArrayList<>();
            for (Object o : list(in, "subtasks")) {
                if (!(o instanceof Map<?, ?> sm)) throw new IllegalArgumentException("Each subtask must be an object with a title.");
                Subtask s = new Subtask(sm.get("id") == null ? 0 : intOf(sm.get("id")), String.valueOf(sm.get("title")));
                s.setCompleted(Boolean.TRUE.equals(sm.get("completed")));
                subs.add(s);
            }
            r.setSubtasks(subs);
        }
        if (in.containsKey("status") && old != null) r.setStatus(findStatus(in.get("status")));
        if (in.containsKey("notes") && old == null) for (Object o : list(in, "notes")) r.getNoteTexts().add(String.valueOf(o));
        return r;
    }

    // ------------------------------------------------------------------ meta and sprint
    private Map<String, Object> meta() {
        List<Object> statuses = new ArrayList<>(), types = new ArrayList<>(), projects = new ArrayList<>();
        for (Status s : db.getStatuses()) statuses.add(map("id", s.getId(), "name", s.getName(), "isDefault", s.isDefaultStatus()));
        for (TaskType t : db.getTaskTypes()) types.add(map("id", t.getId(), "name", t.getName()));
        for (Project p : db.getProjects()) projects.add(map("id", p.getId(), "name", p.getName(), "description", p.getDescription(), "archived", p.isArchived()));
        return map("priorities", List.of("LOW", "MEDIUM", "HIGH"), "frequencies", List.of("DAILY", "WEEKLY", "MONTHLY"),
                "statuses", statuses, "types", types, "projects", projects, "users", userList(db.getUsers()));
    }

    private Map<String, Object> sprint(Map<String, String> q) {
        LocalDate today = LocalDate.now();
        LocalDate day = q.get("date") == null ? today : LocalDate.parse(q.get("date"));
        Sprint sp = Sprint.of(day);
        List<Object> burn = new ArrayList<>();
        for (Analytics.BurnPoint b : Analytics.burndown(db, sp, today)) burn.add(map("day", b.day(), "idealHours", b.ideal(), "remainingHours", b.actual()));
        List<Object> vel = new ArrayList<>();
        for (Map.Entry<Sprint, Double> e : Analytics.velocity(db, Sprint.of(today), 4).entrySet())
            vel.add(map("sprint", e.getKey().number(), "start", e.getKey().start(), "end", e.getKey().end(), "hoursFinished", e.getValue()));
        List<Task> scope = Analytics.sprintScope(db, sp);
        long done = scope.stream().filter(t -> Analytics.isDone(db, t)).count();
        return map("number", sp.number(), "start", sp.start(), "end", sp.end(), "tasks", scope.size(), "tasksDone", done,
                "burndown", burn, "velocity", vel);
    }

    // ------------------------------------------------------------------ administration
    private Object[] adminRoutes(String kind, String method, List<String> seg, Map<String, Object> in, TeamMember me) {
        Integer id = seg.size() > 1 ? intOf(seg.get(1)) : null;
        switch (kind) {
            case "projects":
                if (method.equals("GET") && id == null) return ok(map("projects", meta().get("projects")));
                if (method.equals("POST") && id == null) {
                    Project p = admin.createProject(str(in, "name"), str(in, "description"), me);
                    return created(map("id", p.getId(), "name", p.getName()));
                }
                if (id != null) {
                    Project p = find(db.getProjects(), Project::getId, String.valueOf(id), "project");
                    if (method.equals("PUT")) {
                        admin.updateProject(p, in.containsKey("name") ? str(in, "name") : p.getName(), in.containsKey("description") ? str(in, "description") : p.getDescription(), me);
                        if (in.containsKey("archived")) admin.setArchived(p, Boolean.TRUE.equals(in.get("archived")), me);
                        return ok(map("id", p.getId(), "name", p.getName(), "archived", p.isArchived()));
                    }
                    if (method.equals("DELETE")) {
                        Project repl = in.get("replacementProjectId") == null ? null : find(db.getProjects(), Project::getId, String.valueOf(in.get("replacementProjectId")), "project");
                        admin.deleteProject(p, repl, me);
                        return ok(map("ok", true));
                    }
                }
                break;
            case "users":
                if (method.equals("GET") && id == null) return ok(map("users", userList(db.getUsers())));
                if (method.equals("POST") && id == null) {
                    TeamMember m = admin.createUser(str(in, "fullName"), str(in, "username"), str(in, "email"), str(in, "password"), "ADMIN".equalsIgnoreCase(str(in, "role")), me);
                    return created(userJson(m));
                }
                if (id != null) {
                    User u = find(db.getUsers(), User::getId, String.valueOf(id), "user");
                    if (method.equals("PUT")) {
                        if (in.containsKey("fullName") || in.containsKey("email"))
                            admin.updateUser(u, in.containsKey("fullName") ? str(in, "fullName") : u.getFullName(), in.containsKey("email") ? str(in, "email") : u.getEmail(), me);
                        if (in.containsKey("active")) admin.setActive(u, Boolean.TRUE.equals(in.get("active")), me);
                        if (in.containsKey("password")) admin.resetPassword(u, str(in, "password"), me);
                        return ok(userJson(u));
                    }
                }
                break;
            case "types":
                if (method.equals("GET") && id == null) return ok(map("types", meta().get("types")));
                if (method.equals("POST") && id == null) { TaskType t = admin.addType(str(in, "name"), me); return created(map("id", t.getId(), "name", t.getName())); }
                if (method.equals("DELETE") && id != null) { admin.deleteType(find(db.getTaskTypes(), TaskType::getId, String.valueOf(id), "task type"), me); return ok(map("ok", true)); }
                break;
            default:
                if (method.equals("GET") && id == null) return ok(map("statuses", meta().get("statuses")));
                if (method.equals("POST") && id == null) { Status s = admin.addStatus(str(in, "name"), me); return created(map("id", s.getId(), "name", s.getName())); }
                if (method.equals("DELETE") && id != null) { admin.deleteStatus(find(db.getStatuses(), Status::getId, String.valueOf(id), "status"), me); return ok(map("ok", true)); }
        }
        throw new ApiError(405, "That method is not supported on /api/" + String.join("/", seg) + ".");
    }

    // ------------------------------------------------------------------ small helpers
    private Map<String, Object> userJson(User u) {
        return map("id", u.getId(), "fullName", u.getFullName(), "username", u.getUsername(), "email", u.getEmail(),
                "role", u.isAdmin() ? "ADMIN" : "MEMBER", "active", u.isActive());
    }

    private List<Object> userList(Collection<? extends User> users) {
        List<Object> out = new ArrayList<>();
        for (User u : users) out.add(userJson(u));
        return out;
    }

    private Status findStatus(Object v) {
        if (v == null) throw new IllegalArgumentException("Send the new status as a name (\"Completed\") or an id.");
        String s = String.valueOf(v);
        for (Status st : db.getStatuses()) if (String.valueOf(st.getId()).equals(s) || st.getName().equalsIgnoreCase(s)) return st;
        throw new ApiError(400, "Unknown status: " + s);
    }

    private static <T> T find(Collection<T> items, java.util.function.ToIntFunction<T> id, String wanted, String what) {
        int n = intOf(wanted);
        for (T t : items) if (id.applyAsInt(t) == n) return t;
        throw new ApiError(404, "Unknown " + what + ": " + wanted);
    }

    private static int intOf(Object o) {
        if (o instanceof Number n) return n.intValue();
        try { return Integer.parseInt(String.valueOf(o).trim()); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("A number was expected, not \"" + o + "\"."); }
    }

    private static String str(Map<String, Object> in, String key) {
        Object v = in.get(key);
        return v == null ? null : String.valueOf(v);
    }

    private static List<?> list(Map<String, Object> in, String key) {
        Object v = in.get(key);
        if (!(v instanceof List<?> l)) throw new IllegalArgumentException("\"" + key + "\" must be a list.");
        return l;
    }
}
