package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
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
            ctx.tasks().changeStatus(t, day, s, ctx.user());
            ctx.refreshAll();
            ctx.toast("\u201C" + t.getTitle() + "\u201D moved to " + s.getName());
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
