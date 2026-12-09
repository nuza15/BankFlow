package bankflow;

import bankflow.api.ApiServer;
import bankflow.api.Json;
import bankflow.data.FileTaskRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Starts the REST API on a free port with a temporary data file and calls it like a web or mobile app would. */
public class ApiTest {
    static int failures = 0;
    static String base;
    static final HttpClient http = HttpClient.newHttpClient();

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (!ok) failures++;
    }

    record Res(int status, Object body) {
        @SuppressWarnings("unchecked") Map<String, Object> obj() { return (Map<String, Object>) body; }
        @SuppressWarnings("unchecked") List<Object> tasks() { return (List<Object>) obj().get("tasks"); }
    }

    static Res call(String method, String path, String token, String json) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path)).header("Content-Type", "application/json");
        if (token != null) b.header("Authorization", "Bearer " + token);
        b.method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        return new Res(r.statusCode(), r.body().isEmpty() ? null : Json.parse(r.body()));
    }

    static String login(String user, String pass) throws Exception {
        Res r = call("POST", "/api/login", null, "{\"username\":\"" + user + "\",\"password\":\"" + pass + "\"}");
        return r.status() == 200 ? (String) r.obj().get("token") : null;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> m(Object o) { return (Map<String, Object>) o; }

    public static void main(String[] args) throws Exception {
        FileTaskRepository repo = new FileTaskRepository(Files.createTempDirectory("bankflow-api").resolve("t.dat"));
        ApiServer server = new ApiServer(repo);
        base = "http://localhost:" + server.start(0);
        try {
            // JSON helper
            Object parsed = Json.parse("{\"a\":[1,2.5,\"x\\n\\u00e9\"],\"b\":null,\"c\":true}");
            check("json round trip", Json.write(parsed).equals("{\"a\":[1,2.5,\"x\\né\"],\"b\":null,\"c\":true}"));
            boolean bad = false;
            try { Json.parse("{\"a\":"); } catch (IllegalArgumentException e) { bad = true; }
            check("invalid json is rejected", bad);

            // access control
            check("health is public", call("GET", "/api/health", null, null).status() == 200);
            check("tasks need a token", call("GET", "/api/tasks", null, null).status() == 401);
            check("wrong password gives 401", call("POST", "/api/login", null, "{\"username\":\"admin\",\"password\":\"nope\"}").status() == 401);
            String admin = login("admin", "admin123"), emily = login("emily", "emily123"), james = login("james", "james123");
            check("logins give tokens", admin != null && emily != null && james != null);
            check("me returns the user", "Emily Stone".equals(call("GET", "/api/me", emily, null).obj().get("fullName")));
            check("user data never contains password hashes", !Json.write(call("GET", "/api/users", admin, null).body()).toLowerCase().contains("hash"));

            // reading
            Res today = call("GET", "/api/tasks?date=" + LocalDate.now(), emily, null);
            check("tasks for today are listed", today.status() == 200 && today.tasks().size() >= 4);
            Res mine = call("GET", "/api/tasks?date=" + LocalDate.now() + "&mine=true", emily, null);
            check("mine=true only returns my tasks", !mine.tasks().isEmpty() && mine.tasks().stream().allMatch(t ->
                    ((List<?>) m(t).get("assignees")).stream().anyMatch(a -> "emily".equals(m(a).get("username")))));
            check("meta lists statuses, types and projects", call("GET", "/api/meta", emily, null).obj().get("statuses") instanceof List<?> l && l.size() >= 3);

            // create and change
            String create = "{\"title\":\"API test task\",\"typeId\":" + m(((List<?>) call("GET", "/api/meta", admin, null).obj().get("types")).get(0)).get("id")
                    + ",\"priority\":\"low\",\"estimatedMinutes\":45,\"dates\":[\"" + LocalDate.now() + "\"],\"assigneeIds\":[" + call("GET", "/api/me", emily, null).obj().get("id")
                    + "],\"subtasks\":[{\"title\":\"one\"}]}";
            Res created = call("POST", "/api/tasks", admin, create);
            check("task is created (201)", created.status() == 201 && "LOW".equals(created.obj().get("priority")));
            int id = ((Number) created.obj().get("id")).intValue();
            check("a member can create tasks too", call("POST", "/api/tasks", emily, create.replace("API test task", "By Emily")).status() == 201);
            check("invalid task is rejected (400)", call("POST", "/api/tasks", admin, "{\"title\":\"\"}").status() == 400);
            check("a member cannot change someone else's task", call("POST", "/api/tasks/" + id + "/status", james, "{\"status\":\"In Progress\"}").status() == 403);
            Res prog = call("POST", "/api/tasks/" + id + "/status", emily, "{\"status\":\"In Progress\"}");
            check("assignee changes the status", prog.status() == 200 && "In Progress".equals(m(prog.obj().get("status")).get("name")));
            check("history records the change", Json.write(call("GET", "/api/tasks/" + id + "/history", emily, null).body()).contains("Status changed"));
            check("done works", call("POST", "/api/tasks/" + id + "/done", emily, "{}").status() == 200);
            Res hidden = call("GET", "/api/tasks?date=" + LocalDate.now() + "&hideCompleted=true", emily, null);
            check("done task disappears with hideCompleted", hidden.tasks().stream().noneMatch(t -> ((Number) m(t).get("id")).intValue() == id));
            Res shown = call("GET", "/api/tasks?date=" + LocalDate.now(), emily, null);
            check("done task is still listed without the filter", shown.tasks().stream().anyMatch(t -> ((Number) m(t).get("id")).intValue() == id));
            LocalDate tomorrow = LocalDate.now().plusDays(1);
            check("reschedule moves the date", call("POST", "/api/tasks/" + id + "/reschedule", admin,
                    "{\"from\":\"" + LocalDate.now() + "\",\"to\":\"" + tomorrow + "\"}").status() == 200
                    && Json.write(call("GET", "/api/tasks/" + id, admin, null).body()).contains(tomorrow.toString()));
            check("add a note", call("POST", "/api/tasks/" + id + "/notes", emily, "{\"text\":\"called the customer\"}").status() == 201);
            check("update keeps fields that are not sent", "API test task".equals(call("PUT", "/api/tasks/" + id, admin, "{\"priority\":\"HIGH\"}").obj().get("title")));
            check("delete is allowed for the manager", call("DELETE", "/api/tasks/" + id, admin, null).status() == 200
                    && call("GET", "/api/tasks/" + id, admin, null).status() == 404);

            // administration
            check("a member cannot create projects", call("POST", "/api/projects", emily, "{\"name\":\"X\"}").status() == 403);
            check("an admin can create projects", call("POST", "/api/projects", admin, "{\"name\":\"API project\"}").status() == 201);
            check("duplicate project name is rejected", call("POST", "/api/projects", admin, "{\"name\":\"api project\"}").status() == 400);
            Res reg = call("POST", "/api/register", null, "{\"fullName\":\"Test User\",\"username\":\"tester\",\"password\":\"secret1\"}");
            check("registration creates an inactive account", reg.status() == 201);
            check("inactive account cannot log in yet (403)", call("POST", "/api/login", null, "{\"username\":\"tester\",\"password\":\"secret1\"}").status() == 403);
            int uid = ((Number) m(reg.obj().get("user")).get("id")).intValue();
            check("admin approves the account", call("PUT", "/api/users/" + uid, admin, "{\"active\":true}").status() == 200);
            check("approved account can log in", login("tester", "secret1") != null);

            // sprint and logout
            Res sprint = call("GET", "/api/sprint", emily, null);
            check("sprint has burndown and velocity", sprint.status() == 200 && ((List<?>) sprint.obj().get("burndown")).size() == 14 && ((List<?>) sprint.obj().get("velocity")).size() == 4);
            check("logout invalidates the token", call("POST", "/api/logout", james, "{}").status() == 200 && call("GET", "/api/me", james, null).status() == 401);
            check("unknown endpoint gives 404", call("GET", "/api/nothing", emily, null).status() == 404);
            check("bad date gives 400", call("GET", "/api/tasks?date=31-12-2026", emily, null).status() == 400);
        } finally {
            server.stop();
        }
        System.out.println(failures == 0 ? "\nALL API TESTS PASSED" : "\n" + failures + " API TEST(S) FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }
}
