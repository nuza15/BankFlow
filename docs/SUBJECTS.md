# BankFlow and the four subjects

This document shows where each subject's typical criteria are met in the project. Every row names the file or class
(under `src/bankflow/`) so it can be found and demonstrated. Only things that really exist in the code are listed;
the last section of each subject says what is *not* covered.

Quick tour of what to show: **Dashboard** (data), **My Tasks** and **Done** (user stories), **Edit > Undo** (patterns),
**Sprint** (Scrum), **Insights > Export** (visualisation + threads), `java -cp ... bankflow.SelfTest` (54 automatic checks).

---

## 1. Software Engineering

| Criterion | Where in BankFlow |
|---|---|
| Requirements and analysis | The Word analysis document: actors, use case diagrams (one per use case) and class diagram. Requirements below are traced to code and tests. |
| Design | `docs/diagrams/architecture.png` (layers), `docs/diagrams/sequence_done.png` (sequence diagram), `docs/er_diagram.png` (database), class diagram in the analysis document. |
| Architecture | Four layers: model, data, service, ui. Dependencies point downwards only. Storage is hidden behind the `TaskRepository` interface (file, in-memory, MySQL). |
| Separation of concerns | Screens never talk to storage; they call `TaskController`, `AdminController`, `AuthService`, `Analytics`. |
| Implementation quality | Small classes, records for data (`Sprint`, `TaskRow`, `Completion`), no third-party libraries, comments where the reason is not obvious. |
| Testing | `test/bankflow/SelfTest.java`: 54 automatic checks of the business rules (permissions, filters, scheduler, undo, burndown, exports, login, persistence). `test/bankflow/MySqlTest.java`: 21 checks against a real database server (run only on MariaDB so far). `ScreenshotTool` renders every screen in both themes for visual checks. |
| Version control | One Git branch per week (`week-6`, `week-7`, ...), `main` holds weeks 1 to 5, `ui-redesign` holds the later increments. Commit messages say what and why. |
| Non-functional requirements | Security: PBKDF2 + salt, roles (`Administrator.canManage`, `TeamMember.canManage`). Reliability: database writes are one transaction, fallback to a local file, old or damaged data files are set aside instead of crashing the app. Usability: keyboard shortcuts, command palette, undo, light and dark theme, toasts. Portability: Java 17, no installation of libraries. |
| Documentation | `README.md` (run, reset data, structure), this file, `docs/AGILE.md`, diagrams. |
| Maintenance | Example: the old-data-file crash was fixed by validating data files (`Database.isValid`, `serialVersionUID`), and `run.bat` now shows Java errors. |

### Requirement traceability (examples)

| Requirement | Implemented in | Checked by |
|---|---|---|
| A member can finish their own task and it leaves the board | `TaskActions.markDone`, `TaskFilter.hideCompleted`, `TaskController.tasksOn/search` | `SelfTest` "done task disappears..." |
| A member cannot change somebody else's task | `TeamMember.canManage`, `TaskController.requireManage` | "a member cannot finish someone else's task" |
| Each member sees only their tasks | `MyTasksPanel`, `TaskFilter.onlyMine` | "my tasks only contains tasks assigned to me" |
| Unfinished work moves to the next day with higher priority | `SchedulerService` | scheduler checks in `SelfTest` |
| Actions can be undone | `UndoManager`, `ChangeStatusCommand`, `RescheduleCommand` | "undo restores the old status", "redo applies it again" |
| Managers can export data | `ExportService`, `ReportExporter` implementations | "export as CSV (Excel) writes the file", "failed export reports an ExportException" |
| Passwords are never stored in plain text | `AuthService`, `User` (PBKDF2) | login checks in `SelfTest` |

**Not covered:** formal effort estimation, a requirements tool, and automated UI tests (the UI was checked with rendered screenshots and by clicking through it in a virtual display).

---

## 2. Advanced Programming Techniques

| Technique | Where | Notes |
|---|---|---|
| Interfaces and polymorphism | `TaskRepository` (3 implementations), `Task` (`OneTimeTask`, `RecurringTask`), `User` (`Administrator`, `TeamMember`), `Command`, `ReportExporter`, `Refreshable` | Behaviour is chosen by the object, not by `if` chains. Example: `canManage` differs for admin and member. |
| Design pattern: **Repository** | `TaskRepository` + `FileTaskRepository`, `InMemoryTaskRepository`, `MySqlTaskRepository` | Swap the storage without touching the UI. |
| Design pattern: **Command** (undo / redo) | `Command`, `ChangeStatusCommand`, `RescheduleCommand`, `UndoManager` | Edit > Undo (Ctrl+Z), Redo (Ctrl+Y). Stack limited to 50. |
| Design pattern: **Observer** | `EventBus`, `TaskEvent` (sealed interface with records) | `TaskController` publishes, `MainFrame` subscribes to show toasts. The controller knows nothing about the UI. |
| Design pattern: **Strategy** | `ReportExporter` with `CsvExporter`, `JsonExporter`, `MarkdownExporter` | New format = new class, no change to the caller. |
| Design pattern: **Factory** (simple) | `TaskController.createTask` creates a one-time or recurring task from a request | |
| Parameter object | `TaskRequest` | One object instead of ten arguments. |
| Dependency injection (by hand) | `AppContext` is passed to every screen; no singletons or static state for data | Makes the services testable (`SelfTest` builds its own context). |
| Generics | `Analytics.countBy`, `sumBy`, `top`, `rollingSum` (bounded wildcards `? super T`, `? extends K`); `EventBus.subscribe(Class<E>, Consumer<? super E>)` | Used by the Insights and Sprint screens. |
| Lambdas, method references, streams | Everywhere in `Analytics`, `TaskController.tasksOn/search`, `ExportService.snapshot` | |
| Modern Java (17) | `record` (`Sprint`, `TaskRow`, `Completion`, `BurnPoint`), `sealed interface` (`TaskEvent`), switch expressions, pattern matching for `instanceof` | |
| Collections | `LinkedHashMap` (ordered counts), `ArrayDeque` (undo stacks), `CopyOnWriteArrayList`, `ConcurrentHashMap` | |
| Concurrency | `ExportService`: single-thread `ExecutorService` + `CompletableFuture`; data is copied into immutable `TaskRow`s on the UI thread, so the worker needs no locks. `UndoManager` is `synchronized`; `EventBus` uses thread-safe collections; UI updates go through `SwingUtilities.invokeLater`. | Export never freezes the window. |
| Exceptions | Checked `ExportException`; `SecurityException` for permissions; `IllegalArgumentException` for validation; data-layer `DataAccessException`; user-facing messages in dialogs | Failures are reported, not swallowed. A faulty event listener cannot break the others. |
| I/O and persistence | Java serialization (`FileTaskRepository`), NIO `Files` + UTF-8 writers, JDBC `PreparedStatement` and transactions (`MySqlTaskRepository`) | |
| Security | PBKDF2 with a random salt for passwords | |
| GUI programming | Swing with custom Java2D painting (`Charts`, `Widgets`), `CardLayout`, `GridBagLayout`, drag and drop (`TransferHandler`), event dispatch thread rules | |

**Not covered:** reflection/annotations, JUnit (the project uses a tiny `SelfTest` harness so that no library has to be installed; the checks can be moved to JUnit 5 one-to-one if the lecturer requires it), and parallel streams (the data sets are small).

---

## 3. Agile Software Development

BankFlow is used in two ways: the team worked in weekly increments (see `docs/AGILE.md`), and the application itself supports
Scrum and Kanban practices.

| Agile idea | In the project |
|---|---|
| Product backlog | **Backlog** screen (all tasks, sortable, filterable); the written backlog with priorities is in `docs/AGILE.md`. |
| User stories with acceptance criteria | `docs/AGILE.md` (Given / When / Then). |
| Sprints (time boxes) | **Sprint** screen: two-week sprints calculated from the date (`model/Sprint`), previous / next sprint navigation. |
| Sprint backlog | Sprint screen: the tasks planned in the sprint, grouped To Do / In Progress / Completed, effort in hours. |
| Burndown chart | Sprint screen: remaining effort per day against the ideal line (`Analytics.burndown`). Undo is handled correctly because the audit trail is replayed. |
| Velocity | Sprint screen: hours finished in each of the last six sprints and their average (`Analytics.velocity`). |
| Sprint health | "On track / Ahead / Behind" compares the remaining work with the ideal line. |
| Kanban board, work in progress | **Kanban Board**: columns per status, drag and drop, custom statuses (Types & Statuses). |
| Definition of Done | A task is done when its status is *Completed*; the **Done** button asks about open subtasks first (`TaskActions.markDone`). Written version in `docs/AGILE.md`. |
| Inspect and adapt | Audit trail of every change (`HistoryEntry`), **Insights** charts, and the retrospective in `docs/AGILE.md`. |
| Short feedback loops | One branch and one runnable increment per week. |
| Responding to change | Layered design: the Sprint, Insights, Undo and export features were added without changing the model. |
| Continuous integration (light) | `build.sh` / `build.bat` compile everything, `SelfTest` runs in a few seconds. |

**Not covered:** Scrum events and roles (planning, daily scrum, review, Product Owner) are team practices, so they are described in
`docs/AGILE.md` but cannot be "built". Sprint goals and story points are not stored (effort is the task's estimated duration).
Recurring routine tasks are not counted as sprint commitment.

---

## 4. Data and Information Visualization Systems

All charts are drawn by hand with Java2D (`ui/Charts.java`), driven by real data from the audit trail (`service/Analytics.java`).

| Question the user has | Chart | Why this chart | Where |
|---|---|---|---|
| How is today going (share per status)? | Donut | Few categories, part of a whole | Dashboard |
| How busy are the next days? | Column chart | Compare counts per day | Dashboard, Sprint (velocity) |
| Who carries how much? | Horizontal bars / stacked bars | Ranking and part-to-whole per person, long names fit | Dashboard, Insights (workload) |
| Are we on pace? | Line chart with ideal line (burndown) | Trend over time against a target | Sprint |
| Is the team's output rising or falling? | Line chart, 7-day trailing totals | Time series; the trailing window removes single quiet days | Insights (throughput) |
| When is the team active? | Heat map (weekdays x weeks) | Shows rhythm and gaps in one glance | Insights (activity) |
| Which project takes the effort? | Bar ranking | Comparison of totals | Insights |

**Design decisions** (can be explained in the defence)
- **Same colour, same meaning everywhere**: To Do grey, In Progress blue, Completed green; priority red / amber / green; the teal accent for "the thing you are looking at".
- **Not colour alone**: values are written on bars and segments; legends use labels; tooltips give exact numbers.
- **Interactivity**: hover tooltips with exact values (line, heat map, stacked bars), previous / next sprint, filters, light and dark theme, show/hide completed.
- **Data-ink**: light grid lines, no 3D, no decoration inside charts; whole-number axis ticks.
- **Honest scales**: bars start at zero; the line chart's axis always has four equal steps.
- **Animation** only when a chart first appears (0.75 s ease-out), switchable with `Charts.ANIMATE`.
- **Export**: task list as CSV (opens in Excel), JSON or Markdown, and the Insights page as a PNG image (Insights > Export).
- **Data pipeline**: audit trail -> `Analytics` (pure functions, tested) -> chart components. Charts contain no business logic.

**Note on demo data:** on a fresh installation the app creates demo tasks *and a demo audit trail* for the last sprints
(`Database.seedHistory`) so that the charts are not empty. This is sample data, not real measurements.

**Not covered:** zooming and brushing, linked filtering between charts (clicking a bar does not filter the other charts), and chart types such as maps or networks.
