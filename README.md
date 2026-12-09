# BankFlow (desktop application)

Task management for banking teams. Java 17+, Swing, **no external libraries**, data stored in one local file.

## Database setup (MySQL)

BankFlow stores everything in a MySQL database (13 tables, foreign keys, see `database/schema.sql` and `docs/er_diagram.png`).

1. Install **MySQL Server 8** (or MariaDB 10.x) and start it.
2. Create a database and a user (once). Open MySQL Workbench or the `mysql` client as root and run `database/setup_user.sql`
   (change the password in it).
3. Download the **MySQL Connector/J** jar (https://dev.mysql.com/downloads/connector/j/ , "Platform Independent") and copy it into the `lib` folder.
4. Edit `bankflow.properties`: set `db.user` and `db.password` to what you chose in step 2.
5. Start BankFlow. On the first start it creates the tables itself and fills them with demo data.

If the database cannot be reached, BankFlow shows the problem and offers "Retry" or "Use a local file instead" (`storage=file` in the
properties file does the same permanently). Several people can use the same database at the same time: changes are written
row by row, ids come from the database, and **F5** loads what the others changed.

## Run

    ./run.sh                          (Windows: double-click run.bat)

or `java -cp "bankflow.jar:lib/*" bankflow.App` (Windows: `bankflow.jar;lib/*`). Needs Java 17+.
Build from source (needs a JDK 17+): `./build.sh` (Windows: `build.bat`).

**IntelliJ:** open the folder as a project from existing sources, add `lib/mysql-connector-j-*.jar` under
File > Project Structure > Libraries > + > Java, then run `src/bankflow/App.java` (the working directory must be the project folder,
which is the default, so that `bankflow.properties` is found).

## Reset the data

Login not working or want a clean start? Run `reset.bat` (Windows) or `./reset.sh`. It asks for confirmation, wipes the
file or MySQL tables and recreates the demo accounts and tasks. (Same as `java -cp "bankflow.jar;lib/*" bankflow.App --reset`.)

## Demo accounts

| Username | Password   | Role           |
|----------|------------|----------------|
| admin    | admin123   | Administrator  |
| emily     | emily123    | Team Member    |
| james     | james123    | Team Member    |
| oliver   | oliver123  | Team Member    |

"Request account..." on the login screen creates an inactive account; the administrator approves it in **Team**.

## What it does (analysis -> implementation)

| Analysis                                   | Where in the app |
|--------------------------------------------|------------------|
| FR-01 login / register (admin approval)    | Login dialog, Team screen |
| FR-02..11 Backlog, tasks, subtasks, notes  | Backlog screen, task dialog (Details / Subtasks / Notes tabs) |
| FR-12, 13 statuses (+custom), change status| Drag cards on the Kanban board, right-click menu, Types & Statuses screen |
| FR-14, 15 recurring tasks, own occurrences | Task dialog "Repeat"; every occurrence has its own status |
| FR-16, 17 auto-reschedule + priority bump  | `SchedulerService`: runs at start-up for every missed day and when midnight passes; Tools > "Run end-of-day..." (admin) to demonstrate |
| FR-18 Daily Kanban Board                   | Kanban Board screen |
| FR-19, 20 Calendar day/week/month, drag    | Calendar screen; drag a task to another day |
| FR-21 search and filter                    | Filter bar (search, my tasks, assignee, project, priority, type) |
| FR-22..25 roles, projects, members, types  | Administration section (admin only) |
| FR-26 history log                          | History tab of every task (the scheduler appears as "System Scheduler") |

## Look and feel

Custom theme on top of the JDK's Nimbus look and feel (still no libraries, no image files; everything is drawn in code):

- **Sprint** page (two-week sprints, burndown chart, velocity, sprint backlog) and **Insights** page (throughput line chart, activity heat map,
  workload bars, effort per project, hover tooltips) with **Export** to CSV / JSON / Markdown / PNG.
- **Undo / redo** (Ctrl+Z / Ctrl+Y) for status changes and rescheduling.
- **My Tasks** page for every user: only the tasks assigned to them, grouped (Overdue / Today / Tomorrow / Next 7 days / Later),
  each with a **Done** button. Team members land here after login.
- **Done button** on Kanban cards, in My Tasks and in the right-click menu: the task is completed and disappears from the board,
  calendar and backlog. The **Show completed** switch in the filter bar (or on My Tasks) brings finished tasks back.
- **Dashboard** as the start screen: KPI cards, animated status donut, 7-day workload chart, per-member load bars,
  "needs attention" list and recent activity.
- **Command palette** (`Ctrl+K`): jump to any screen, run an action or search tasks from the keyboard.
- **Light and dark theme** (sidebar button or View menu), remembered between runs.
- **Toasts** for feedback instead of a silent status bar, **drag ghost** when moving cards on the board,
  hover effects on cards and table rows, coloured Kanban columns, gradient buttons and avatars.
- Split-screen login window with the BankFlow logo mark.

Screenshots are in `docs/screenshots/` (generated with `test/bankflow/ScreenshotTool.java`).

## Desktop-specific behaviour

Menu bar with mnemonics and keyboard shortcuts (Ctrl/Cmd+N, 1-6, F, T, Left/Right, F5, F1 lists them all),
sidebar navigation, drag and drop, right-click context menus, double-click to open, Enter/Delete in tables,
sortable columns, tooltips, status bar, remembered window size/position, native look and feel,
MySQL storage (or a local file when no server is available), end-of-day timer.

## Code structure (matches the class diagram)

    bankflow.model    User > TeamMember > Administrator, Task > OneTimeTask / RecurringTask,
                      Project, TaskType, Status, Subtask, Note, HistoryEntry, RecurrenceRule, Occurrence, Priority, Frequency, TaskRequest
    bankflow.data     TaskRepository (interface), FileTaskRepository, Database, PasswordUtil
    bankflow.service  TaskController, TaskFilter, SchedulerService, AuthService, AdminController
    bankflow.ui       MainFrame, Backlog/Kanban/Calendar panels, TaskDialog, admin panels, LoginDialog

Differences from the class diagram: the operations drawn on TeamMember/Administrator live in `TaskController` and
`AdminController` (controller pattern, so the model stays free of database code); `Task.reschedule(from, to)` takes the
occurrence date; `RecurringTask.generate(day, initial)` creates the incomplete occurrence of one day.

## Tests

    java -cp "bankflow.jar:lib/*" bankflow.MySqlTest my-test.properties     (needs an EMPTY test database; same keys as bankflow.properties)

21 checks against a real MySQL server: schema creation, load/save of every entity, two clients working at once, unique ids, reload, cascade delete.

Business rules without a database:

    ./build.sh && java -cp out bankflow.SelfTest

54 console checks of the business rules (escalation, recurring occurrences, catch-up, permissions, filters, login, persistence, Done / My Tasks,
sprints and burndown, undo / redo, event bus, generic analytics, exports).

## REST API (web and mobile apps)

    ./build.sh && ./api.sh 8080        (Windows: build.bat, then api.bat)

`bankflow.api.ApiServer` exposes the same services as JSON over HTTP, so the web and mobile apps share the **same MySQL database and the same rules** as the
desktop app (login with a bearer token, tasks, Done, reschedule, notes, history, sprint data, administration). Only the JDK is used.
All endpoints, JSON shapes and examples are in [docs/API.md](docs/API.md).

    java -cp out bankflow.ApiTest

35 checks start the API on a free port with a temporary data file and call it with `java.net.http.HttpClient`.

## Progress
| Week | Content | Status |
|------|---------|--------|
| 1-5 | Domain model, PBKDF2 authentication, file storage, **Backlog**, **Daily Kanban board**, **Calendar**, `SchedulerService` (end-of-day rescheduling, priority +1) | done |
| 6 | Administration: `AdminController`, **Projects**, **Team**, **Types & Statuses** | done |
| 7 | **MySQL** database (`MySqlTaskRepository`, schema), `bankflow.properties`, build/run scripts, reset option | done |
| 8 | Self-tests (54 checks of the business rules) | done |
| 9 | **Done** button and **My Tasks**, dashboard, command palette, light/dark theme, **Sprint** (burndown, velocity) and **Insights** pages, undo/redo, report export | done |
| extra | **REST API** for the web and mobile apps (`bankflow.api`, `docs/API.md`, 35 checks) | done |
| 10 | Documentation: subject criteria, Agile document (backlog, user stories, retrospective), diagrams, final report and presentation | to do |
