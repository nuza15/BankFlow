package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import bankflow.service.ChangeStatusCommand;
import java.awt.Component;
import java.time.LocalDate;
import javax.swing.*;

/** Actions shared by the Backlog, the Kanban board and the Calendar. */
public final class TaskActions {
    private TaskActions() { }

    public static void open(AppContext ctx, Task t, LocalDate preset) {
        TaskDialog.show(ctx, t, preset);
    }

    public static void changeStatus(AppContext ctx, Component parent, Task t, LocalDate day, Status s) {
        try {
            Status completed = ctx.db().completed();
            if (s.equals(completed) && t.hasOpenSubtasks()) {
                int r = JOptionPane.showConfirmDialog(parent, "This task still has open subtasks. Complete it anyway?",
                        "Open subtasks", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
                if (r != JOptionPane.OK_OPTION) return;
            }
            Status old = t.getStatusOn(day, ctx.db().todo());
            if (!old.equals(s)) ctx.undo().run(new ChangeStatusCommand(ctx.tasks(), t, day, old, s, ctx.user()));
            ctx.refreshAll();
        } catch (RuntimeException ex) {
            UiUtil.showError(parent, ex);
            ctx.refreshAll();
        }
    }

    /** The "Done" button: completes the task for that day. Finished tasks are hidden unless "Show completed" is on. */
    public static void markDone(AppContext ctx, Component parent, Task t, LocalDate day) {
        try {
            if (t.hasOpenSubtasks()) {
                int r = JOptionPane.showConfirmDialog(parent, "This task still has open subtasks. Mark it as done anyway?",
                        "Open subtasks", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
                if (r != JOptionPane.OK_OPTION) return;
            }
            Status old = t.getStatusOn(day, ctx.db().todo());
            if (!old.equals(ctx.db().completed())) ctx.undo().run(new ChangeStatusCommand(ctx.tasks(), t, day, old, ctx.db().completed(), ctx.user()));
            ctx.refreshAll();
        } catch (RuntimeException ex) {
            UiUtil.showError(parent, ex);
            ctx.refreshAll();
        }
    }

    public static void delete(AppContext ctx, Component parent, Task t) {
        int r = JOptionPane.showConfirmDialog(parent, "Delete the task \"" + t.getTitle() + "\"? This cannot be undone.",
                "Delete task", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (r != JOptionPane.OK_OPTION) return;
        try {
            ctx.tasks().deleteTask(t, ctx.user());
            ctx.refreshAll();
        } catch (RuntimeException ex) {
            UiUtil.showError(parent, ex);
        }
    }

    public static JPopupMenu popup(AppContext ctx, Component parent, Task t, LocalDate day) {
        JPopupMenu m = new JPopupMenu();
        boolean can = ctx.user().canManage(t);
        JMenuItem open = new JMenuItem(can ? "Open / Edit..." : "Open...");
        open.addActionListener(e -> open(ctx, t, day));
        m.add(open);
        boolean isDone = t.getStatusOn(day, ctx.db().todo()).equals(ctx.db().completed());
        JMenuItem done = new JMenuItem("Mark as done");
        done.setEnabled(can && !isDone);
        done.addActionListener(e -> markDone(ctx, parent, t, day));
        m.add(done);
        JMenu move = new JMenu("Move to status");
        move.setEnabled(can);
        Status current = t.getStatusOn(day, ctx.db().todo());
        for (Status s : ctx.db().getStatuses()) {
            JMenuItem it = new JCheckBoxMenuItem(s.getName(), s.equals(current));
            it.addActionListener(e -> changeStatus(ctx, parent, t, day, s));
            move.add(it);
        }
        m.add(move);
        m.addSeparator();
        JMenuItem del = new JMenuItem("Delete...");
        del.setEnabled(can);
        del.addActionListener(e -> delete(ctx, parent, t));
        m.add(del);
        return m;
    }
}
