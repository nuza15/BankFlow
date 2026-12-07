# BankFlow: Agile documentation

## 1. Vision
BankFlow gives a bank's back-office team one place to plan, assign and finish daily work, with a clear audit trail.

**Users:** *Administrator* (plans work, manages team and projects) and *Team member* (does the work).

## 2. Product backlog (MoSCoW)

| # | Item | Priority | Status |
|---|---|---|---|
| 1 | Log in with roles (admin / member) | Must | Done (weeks 2-3) |
| 2 | Create, edit, delete tasks with type, priority, project, assignees, dates, subtasks, notes | Must | Done (weeks 2-3) |
| 3 | Backlog list with search and filters | Must | Done (week 3) |
| 4 | Kanban board per day, drag and drop | Must | Done (week 4) |
| 5 | Calendar (day, week, month) with drag to reschedule | Must | Done (week 5) |
| 6 | Recurring tasks and automatic roll-over with priority +1 | Must | Done (weeks 2 and 5) |
| 7 | Administration: projects, team approval, custom statuses | Must | Done (week 6) |
| 8 | MySQL storage with file fallback | Should | Done (week 7) |
| 9 | Dashboard, command palette, light / dark theme | Should | Done (UI redesign) |
| 10 | "Done" button; finished tasks disappear | Should | Done |
| 11 | "My Tasks" page per user | Should | Done |
| 12 | Undo / redo | Should | Done |
| 13 | Sprint view with burndown and velocity | Should | Done |
| 14 | Insights (charts) and export | Should | Done |
| 15 | E-mail or desktop notifications for due tasks | Could | Open |
| 16 | Comments with @mentions | Could | Open |
| 17 | Linked filtering between charts | Could | Open |
| 18 | Mobile or web version | Won't (this semester) | - |

## 3. User stories and acceptance criteria

**US-10 Finish a task**
As a team member I want to press **Done** on my task so that it leaves my board and I can focus on what is left.
- *Given* a task assigned to me, *when* I press Done, *then* its status becomes Completed and it disappears from Kanban, Calendar and Backlog.
- *Given* the task has open subtasks, *when* I press Done, *then* the app asks for confirmation first.
- *Given* a task assigned to someone else, *when* I am a team member, *then* I cannot finish it.
- *Given* I turn on "Show completed", *then* finished tasks are visible again.

**US-11 See only my work**
As a team member I want a **My Tasks** page so that I see only what is assigned to me, grouped by when it is due.
- *Given* tasks of several people, *when* I open My Tasks, *then* only my tasks are listed.
- Tasks are grouped Overdue / Today / Tomorrow / Next 7 days / Later, each with a Done button.

**US-12 Undo a mistake**
As a user I want to undo my last change so that a wrong click is not a problem.
- *When* I change a status or reschedule a task and press Ctrl+Z, *then* the previous state returns; Ctrl+Y applies it again.
- The audit trail shows both steps.

**US-13 Follow the sprint**
As an administrator I want a burndown chart and velocity so that I can see whether the sprint is on track.
- *Given* tasks planned in the current two-week sprint, *then* the chart shows remaining hours per day against the ideal line.
- *Then* the card "Sprint health" shows On track, Ahead or Behind.
- I can open earlier and later sprints.

**US-14 Understand and share the data**
As an administrator I want charts and an export so that I can discuss the team's output.
- Hovering a chart shows exact values. Export writes CSV, JSON or Markdown in the background without freezing the window.

**US-06 Unfinished work moves on**
As an administrator I want unfinished tasks to move to the next day with a higher priority so that nothing is forgotten.
- *Given* an unfinished one-time task from yesterday, *when* the day changes, *then* it is scheduled for today and Low becomes Medium, Medium becomes High.

## 4. Definition of Ready / Done

**Ready:** the story has an acceptance criterion, a priority, and can be finished in one week.

**Done (for a story):**
1. Code compiled and works for the main path and for the error path.
2. Business rule covered by a check in `SelfTest` (all checks green).
3. Screen looked at in light and dark theme.
4. README or docs updated when behaviour changed.
5. Committed on the week's branch with a clear message.

**Done (for a task in the app):** status *Completed*, open subtasks confirmed.

## 5. Increments (iterations)

| Iteration | Goal | Branch |
|---|---|---|
| Week 1 | Starter scaffold | `main` (first commit) |
| Week 2 | Domain model, password hashing, demo data, authentication | `main` |
| Week 3 | Storage layer, `TaskController`, `TaskFilter`, theme, login, main window, Backlog with task form | `main` |
| Week 4 | Daily Kanban board with drag and drop | `main` |
| Week 5 | Calendar and `SchedulerService` (roll-over, priority +1) | `main` |
| Week 6 | Administration: projects, team, types and statuses | `week-6` |
| Week 7 | MySQL, self-tests, build scripts, README | `week-7` |
| Increment 8 | UI redesign, Done button, My Tasks | `ui-redesign` |
| Increment 9 | Sprint, Insights, undo / redo, export, subject documentation | `ui-redesign` |

## 6. Scrum events used by the team
(Adjust to what your team really did.)
- **Sprint planning:** at the start of each week choose the backlog items for the week.
- **Weekly report** = sprint review: demonstrate the running increment and the GitHub branch.
- **Retrospective:** at the end of each week, see below.

## 7. Retrospective (from the real events of the project)

**What went well**
- The layered design let new features (Sprint, Insights, undo, export) be added without touching the model.
- One branch per week kept every increment runnable and reviewable.
- A self-test harness gave quick feedback (54 checks in a few seconds).

**What did not go well**
- Old saved data from an earlier version crashed the new version (null lists).
- `run.bat` started the app with `javaw`, which hides every error, so a missing or old Java looked like "the app does not open".
- Layout bug: charts collapsed when the window was narrow (GridBag uses minimum sizes).
- The UI could only be tested headlessly at first, which hides real-window problems.

**What we change**
- Data files are validated and set aside if they are from an older version (done).
- `run.bat` shows the Java version and the error text (done).
- Custom components now declare a sensible minimum size (done).
- Before each report: run the app in a real window and click through the main flow (ongoing).
