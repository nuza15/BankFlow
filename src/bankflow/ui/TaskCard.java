package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import java.awt.*;
import java.time.LocalDate;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** A task card on the Kanban board. Drag it to another column to change its status. */
public class TaskCard extends Widgets.RoundedPanel {
    public TaskCard(AppContext ctx, Task t, LocalDate day) {
        super(new BorderLayout());
        boolean done = t.getStatusOn(day, ctx.db().todo()).equals(ctx.db().completed());
        accent(UiUtil.priorityColor(t.getPriority())).arc(12).pad(10, 16, 10, 12).hoverable();

        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        JLabel title = new JLabel(t.getTitle());
        title.setFont(Theme.font(Font.BOLD, 13.5f));
        title.setForeground(done ? Theme.MUTED : Theme.TEXT);
        top.add(title, BorderLayout.CENTER);
        JPanel pillWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pillWrap.setOpaque(false);
        pillWrap.add(Widgets.Pill.priority(t.getPriority()));
        top.add(pillWrap, BorderLayout.EAST);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        box.add(top);

        String meta = (t.getType() == null ? "" : t.getType().getName()) + (t.getProject() == null ? "" : "  \u00B7  " + t.getProject().getName());
        JLabel metaL = new JLabel(meta);
        metaL.setFont(Theme.font(Font.PLAIN, 11.5f));
        metaL.setForeground(Theme.MUTED);
        metaL.setAlignmentX(Component.LEFT_ALIGNMENT);
        metaL.setBorder(new EmptyBorder(2, 0, 8, 0));
        box.add(metaL);

        JPanel bottom = new JPanel(new BorderLayout(6, 0));
        bottom.setOpaque(false);
        bottom.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel info = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        info.setOpaque(false);
        JLabel dur = new JLabel(UiUtil.duration(t.getEstimatedMinutes()));
        dur.setFont(Theme.font(Font.PLAIN, 11.5f));
        dur.setForeground(Theme.MUTED);
        dur.setToolTipText("Estimated duration");
        info.add(dur);
        if (!t.getSubtasks().isEmpty()) {
            long d = t.getSubtasks().stream().filter(Subtask::isCompleted).count();
            info.add(new Widgets.MiniBar((int) d, t.getSubtasks().size()));
            JLabel sub = new JLabel(t.subtaskProgress());
            sub.setFont(Theme.font(Font.PLAIN, 11.5f));
            sub.setForeground(Theme.MUTED);
            info.add(sub);
        }
        if (t instanceof RecurringTask r) {
            Widgets.Pill p = Widgets.Pill.colored(r.getRule().toString(), new Color(0x7C6BF0));
            info.add(p);
        }
        bottom.add(info, BorderLayout.WEST);
        JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        east.setOpaque(false);
        if (!done && ctx.user().canManage(t)) {
            Widgets.DoneButton b = new Widgets.DoneButton();
            b.addActionListener(e -> TaskActions.markDone(ctx, this, t, day));
            east.add(b);
        }
        east.add(new Widgets.AvatarStack(t.getAssignees(), 22));
        bottom.add(east, BorderLayout.EAST);
        bottom.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        box.add(bottom);
        add(box, BorderLayout.CENTER);

        setToolTipText("<html><b>" + escape(t.getTitle()) + "</b><br>" + escape(t.getDescription().isEmpty() ? "(no description)" : t.getDescription())
                + "<br><i>Double-click to open, drag to change status, right-click for more.</i></html>");
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
