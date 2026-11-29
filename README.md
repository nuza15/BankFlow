# BankFlow

This is an intentionally incomplete starter-stage scaffold based on the original BankFlow package and file structure.

## Included
- Original package layout and Java filenames.
- A basic `Database` data container.
- `TaskRepository` storage interface.
- `FileTaskRepository` using Java object serialization.
- `AppContext` and a runnable `App.main()` that loads and saves the database.

## Not implemented yet
The model, service, and Swing UI classes are placeholders with TODO comments. The database's default status initialization is also intentionally incomplete because the full `Status` model has not been implemented.

## Compile and run
From the project folder:

The application stores its data in `~/.bankflow/bankflow.dat`.


## Progress
| Week | Content |
|------|---------|
| 1-5 | Starter scaffold, domain model and PBKDF2 authentication, file storage, `TaskController`/`TaskFilter`, theme, login and main window, **Backlog** with task form, search and filters, **Daily Kanban board** (drag and drop), **Calendar** (day/week/month, drag to reschedule), `SchedulerService` (end-of-day rescheduling, priority +1) |
| 6 | Administration: `AdminController`, **Projects**, **Team**, **Types & Statuses** |

Demo accounts: admin/admin123 (Administrator), nino/nino123, luka/luka123, giorgi/giorgi123 (Team Members).
Delete `~/.bankflow/bankflow.dat` when you start a new week so the demo data is recreated.

Run: open the project in IntelliJ and run `src/bankflow/App.java` (Java 17+).
