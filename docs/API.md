# BankFlow REST API

The API lets the **web** and **mobile** apps use the same data and the same rules as the desktop app
(permissions, history, end-of-day rescheduling). It is plain JSON over HTTP.

## Run it
```
java -cp bankflow.jar bankflow.api.ApiServer 8080
```
(or `api.bat` / `./api.sh`). It reads `bankflow.properties` exactly like the desktop app: `storage=mysql` uses the shared
MySQL database, otherwise a local file. With MySQL the MySQL connector jar must be on the class path (the scripts add `lib/*`).

* Base URL: `http://<server>:8080/api`
* Every answer is JSON. Errors look like `{"error": "message you can show the user"}`.
* Dates are `YYYY-MM-DD`. Times are `YYYY-MM-DDTHH:MM:SS`.
* CORS is open (`*`), so a browser app on another address may call it.
* The API is plain HTTP. For a real deployment put HTTPS in front of it (hosting platforms and reverse proxies do this).

## Login
```
POST /api/login        {"username":"admin","password":"admin123"}
→ 200 {"token":"...","expiresInHours":12,"user":{...}}
```
Send the token with every other request: `Authorization: Bearer <token>`.
Demo accounts: `admin/admin123` (administrator), `emily/emily123`, `james/james123`, `oliver/oliver123` (team members).

| Status | Meaning |
|---|---|
| 200 / 201 | OK / created |
| 400 | invalid input (message says what) |
| 401 | not logged in, wrong password, or token expired |
| 403 | not allowed (for example a member editing someone else's task) or account not approved |
| 404 | unknown endpoint or id |
| 503 | the database is not reachable |

## Endpoints

### Account
| Method and path | What it does |
|---|---|
| `GET /api/health` | no login needed; `{"status":"ok"}` |
| `POST /api/login` | see above |
| `POST /api/register` | `{"fullName","username","email","password"}`; creates an **inactive** account, an admin must approve it |
| `GET /api/me` | the logged-in user |
| `POST /api/logout` | ends the session |
| `GET /api/meta` | everything for dropdowns: statuses, types, projects, users, priorities, frequencies |

### Tasks
| Method and path | What it does |
|---|---|
| `GET /api/tasks` | all tasks (Backlog). Query parameters below |
| `GET /api/tasks?date=2026-12-10` | tasks scheduled on that day, with each task's status **on that day** (Kanban, Calendar, My Tasks) |
| `GET /api/tasks/{id}` | one task with subtasks, notes (and occurrences for recurring tasks) |
| `POST /api/tasks` | create a task |
| `PUT /api/tasks/{id}` | change a task. Fields you do not send stay as they are |
| `DELETE /api/tasks/{id}` | delete (creator, assignee or admin) |
| `POST /api/tasks/{id}/status` | `{"status":"In Progress","date":"2026-12-10"}`. `status` is a name or an id. `date` is optional (today) and matters for recurring tasks |
| `POST /api/tasks/{id}/done` | the Done button: `{"date":"2026-12-10"}` (optional) |
| `POST /api/tasks/{id}/reschedule` | `{"from":"2026-12-10","to":"2026-12-11","occurrenceOnly":false}`. For a recurring task, `occurrenceOnly:true` moves a single day, otherwise the whole series |
| `POST /api/tasks/{id}/notes` | `{"text":"..."}` |
| `GET /api/tasks/{id}/history` | the audit trail |

List filters (all optional, combined with AND): `q` (search text), `mine=true` (only tasks assigned to me, **My Tasks**),
`hideCompleted=true` (what the desktop does by default), `project={id}`, `type={id}`, `priority=LOW|MEDIUM|HIGH`, `assignee={userId}`, `date=`.

**Create a task**
```
POST /api/tasks
{
  "title": "Verify KYC documents",
  "description": "optional",
  "typeId": 5,
  "priority": "HIGH",
  "estimatedMinutes": 90,
  "dates": ["2026-12-10"],
  "projectId": 12,
  "assigneeIds": [14],
  "subtasks": [{"title": "Check passport"}, {"title": "Proof of address", "completed": true}],
  "notes": ["optional first note"],
  "recurrence": {"frequency": "WEEKLY", "interval": 1}      // leave out for a one-time task
}
```
Required: `title`, `typeId`, `priority`, `estimatedMinutes` (> 0) and at least one date. The first date of a recurring task is the start of the series.

**A task as JSON**
```
{
  "id": 21, "title": "...", "description": "...",
  "type": {"id": 5, "name": "KYC Review"}, "project": {"id": 12, "name": "Loan Processing"},
  "priority": "HIGH",
  "status": {"id": 3, "name": "To Do"},   "statusDate": "2026-12-10",   // statusDate is null unless you asked with ?date=
  "estimatedMinutes": 90, "recurring": false, "recurrence": {"frequency":"WEEKLY","interval":1},   // only for recurring tasks
  "dates": ["2026-12-10"], "nextDate": "2026-12-10",
  "assignees": [{"id":14,"fullName":"Emily Stone","username":"emily","email":"...","role":"MEMBER","active":true}],
  "createdBy": 13, "subtaskProgress": "1/2"
}
```
`GET /api/tasks/{id}` adds `subtasks`, `notes` and (recurring) `occurrences`.

### Sprint
`GET /api/sprint?date=2026-12-10` returns the 14-day sprint that contains the date (default today):
`number, start, end, tasks, tasksDone, burndown[{day, idealHours, remainingHours}]` (`remainingHours` is `null` for future days) and
`velocity[{sprint, start, end, hoursFinished}]` for the last 4 sprints.

### Administration (administrator only, otherwise 403)
| Method and path | What it does |
|---|---|
| `GET/POST /api/projects` | list / `{"name","description"}` |
| `PUT /api/projects/{id}` | `{"name","description","archived"}` |
| `DELETE /api/projects/{id}` | `{"replacementProjectId": 3}` (optional) moves its tasks there |
| `GET/POST /api/users` | list / `{"fullName","username","email","password","role":"ADMIN"|"MEMBER"}` |
| `PUT /api/users/{id}` | `{"fullName","email","active","password"}`; use `active:true` to approve a registration, `password` to reset it |
| `GET/POST /api/types`, `DELETE /api/types/{id}` | task types (a type used by tasks cannot be deleted) |
| `GET/POST /api/statuses`, `DELETE /api/statuses/{id}` | custom statuses (the three default ones are fixed) |

## Examples (curl)
```
TOKEN=$(curl -s -X POST localhost:8080/api/login -d '{"username":"emily","password":"emily123"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')
curl -H "Authorization: Bearer $TOKEN" "localhost:8080/api/tasks?mine=true&hideCompleted=true&date=$(date +%F)"
curl -X POST -H "Authorization: Bearer $TOKEN" localhost:8080/api/tasks/21/done -d '{}'
```
JavaScript (web or React Native):
```js
const res = await fetch(BASE + "/api/tasks?mine=true", { headers: { Authorization: "Bearer " + token } });
const { tasks } = await res.json();
```

## How it works with the shared database
* The API and the desktop app use the **same MySQL database** and the same rules. A task changed through the API appears in the desktop app after F5.
* The API reloads the database before every request, so it always sees changes made by the desktop app.
* Saves only write the rows that changed. If two people change the *same* task at the same moment, the last save wins.
* The end-of-day rule (unfinished one-time tasks move to tomorrow, priority +1) runs when the API starts and every 10 minutes after that. It is safe to run in several places: a day is only processed once.
* Tokens live in the API's memory. Restarting the server logs everyone out. Tokens last 12 hours.
* Passwords are never returned. They are stored as PBKDF2-HMAC-SHA256 hashes exactly like the desktop app.

## Limits (be honest about these in the report)
* One server process, one request at a time. Fine for a project, not for thousands of users.
* No HTTPS inside the program; use a hosting platform or reverse proxy for TLS.
* Tested with 35 automatic checks (`test/bankflow/ApiTest.java`) on file storage. The MySQL path uses the same repository code as the desktop app but the API itself was not run against a MySQL server in this environment.
