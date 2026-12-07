# BankFlow

A banking-themed desktop task manager written in Java 17 with Swing (Software Engineering project 2026-2027).
Teams plan daily work in a **Backlog**, a **Kanban board** and a **Calendar**; unfinished tasks are rescheduled automatically
with a higher priority; administrators manage projects, team members and statuses.

## Run
Open the project in IntelliJ IDEA (Java 17 or newer) and run `src/bankflow/App.java`.
Data is stored in `~/.bankflow/bankflow.dat`. Delete this file to start again with fresh demo data.

## Demo accounts
| Username | Password | Role |
|---|---|---|
| admin | admin123 | Administrator |
| nino | nino123 | Team Member |
| luka | luka123 | Team Member |
| giorgi | giorgi123 | Team Member |

## Structure
```
model    domain classes: Task (OneTimeTask, RecurringTask), User (Administrator, TeamMember), Project, Status, ...
data     TaskRepository (interface), FileTaskRepository (serialization), InMemoryTaskRepository, PasswordUtil (PBKDF2)
service  TaskController, TaskFilter, SchedulerService, AuthService, AdminController
ui       Swing screens: Login, Backlog, Kanban, Calendar, Projects, Team, Types & Statuses
```

## Progress
| Week | Content | Status |
|------|---------|--------|
| 1 | Starter scaffold, storage interface | done |
| 2 | Domain model, PBKDF2 password hashing, demo data, authentication | done |
| 3 | Storage layer, `TaskController`, `TaskFilter`, theme, login, main window, **Backlog** with task form | done |
| 4 | **Daily Kanban board** with drag and drop | done |
| 5 | **Calendar** (day/week/month) and `SchedulerService` (end-of-day rescheduling, priority +1) | done |
| 6 | **Administration**: `AdminController`, Projects, Team, Types & Statuses | done |
| 7 | MySQL database with file fallback, build scripts | to do |
| 8 | Self-tests (business rules) | to do |
| 9 | "Done" button, "My Tasks" page, dashboard, UI polish | to do |
| 10 | Final documentation, diagrams, report | to do |
