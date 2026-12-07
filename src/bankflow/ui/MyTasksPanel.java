package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import bankflow.service.TaskFilter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** "My Tasks": only the tasks assigned to the logged-in user, grouped by when they are due, each with a Done button. */
public class MyTasksPanel extends JPanel implements Refreshable {
    private record Entry(Task task, LocalDate day, boolean done) { }

    private final AppContext ctx;
    private final JPanel headerHolder = new JPanel(new BorderLayout());
    private final JPanel list = new JPanel();
    private final Widgets.AppToggle showDone = new Widgets.AppToggle("Show completed", false);

    public MyTasksPanel(AppContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 0));
        setOpaque(false);
        setBorder(new EmptyBorder(18, 22, 14, 22));
        headerHolder.setOpaque(false);
        add(headerHolder, BorderLayout.NORTH);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setOpaque(false);
        JPanel holder = new UiUtil.WidthTrackingPanel(new BorderLayout());
        holder.setOpaque(false);
        holder.add(list, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(holder);
        Widgets.thinScroll(sp);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(sp, BorderLayout.CENTER);
        showDone.addActionListener(e -> refresh());
        refresh();
    }

    private boolean isDone(Task t, LocalDate day) { return t.getStatusOn(day, ctx.db().todo()).equals(ctx.db().completed()); }

    /** One row per task: its next open date, or (for a finished task) the day it was finished. */
    private List<Entry> collect() {
        LocalDate today = LocalDate.now();
        TaskFilter f = new TaskFilter();
        f.setOnlyMine(true);
        f.setCurrentUser(ctx.user());
        List<Entry> out = new ArrayList<>();
        for (Task t : ctx.tasks().search(f)) {
            if (t.isRecurring()) {
                LocalDate open = null;
                for (int i = 0; i <= 60 && open == null; i++) {
                    LocalDate d = today.plusDays(i);
                    if (t.occursOn(d) && !isDone(t, d)) open = d;
                }
                if (open != null) out.add(new Entry(t, open, false));
                if (t.occursOn(today) && isDone(t, today)) out.add(new Entry(t, today, true));
            } else {
                LocalDate d = t.getNextDate(today);
                out.add(new Entry(t, d, isDone(t, d)));
            }
        }
        return out;
    }

    @Override public void refresh() {
        List<Entry> all = collect();
        List<Entry> open = all.stream().filter(e -> !e.done()).toList();
        List<Entry> done = all.stream().filter(Entry::done).toList();
        LocalDate today = LocalDate.now();

        headerHolder.removeAll();
        String sub = open.size() + " open  ·  " + done.size() + " completed  ·  assigned to " + ctx.user().getFullName();
        Widgets.AppButton add = new Widgets.AppButton("+ New Task").primary();
        add.addActionListener(e -> TaskActions.open(ctx, null, today));
        headerHolder.add(Widgets.header("My Tasks", sub, Widgets.buttonRow(showDone, add)), BorderLayout.CENTER);

        list.removeAll();
        Comparator<Entry> order = Comparator.comparing(Entry::day).thenComparing(e -> e.task().getPriority(), Comparator.reverseOrder())
                .thenComparing(e -> e.task().getTitle());
        List<Entry> overdue = new ArrayList<>(), now = new ArrayList<>(), tomorrow = new ArrayList<>(), week = new ArrayList<>(), later = new ArrayList<>();
        for (Entry e : open) {
            if (e.day().isBefore(today)) overdue.add(e);
            else if (e.day().equals(today)) now.add(e);
            else if (e.day().equals(today.plusDays(1))) tomorrow.add(e);
            else if (!e.day().isAfter(today.plusDays(7))) week.add(e);
            else later.add(e);
        }
        section("Overdue", overdue, order, UiUtil.priorityColor(Priority.HIGH));
        section("Today", now, order, Theme.ACCENT);
        section("Tomorrow", tomorrow, order, new Color(0x3B82F6));
        section("Next 7 days", week, order, new Color(0x7C6BF0));
        section("Later", later, order, Theme.MUTED);
        if (open.isEmpty()) list.add(emptyState(all.isEmpty()));
        if (showDone.isSelected()) section("Completed", new ArrayList<>(done), order, new Color(0x22A06B));
        list.revalidate();
        list.repaint();
        headerHolder.revalidate();
        headerHolder.repaint();
    }

    private void section(String title, List<Entry> entries, Comparator<Entry> order, Color color) {
        if (entries.isEmpty()) return;
        entries.sort(order);
        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        head.setOpaque(false);
        head.setAlignmentX(Component.LEFT_ALIGNMENT);
        head.setBorder(new EmptyBorder(14, 2, 8, 0));
        head.add(new Widgets.Dot(color));
        JLabel l = new JLabel(title);
        l.setFont(Theme.font(Font.BOLD, 13.5f));
        l.setForeground(Theme.TEXT);
        head.add(l);
        head.add(new Widgets.Pill(String.valueOf(entries.size()), Theme.MUTED, Theme.CARD));
        head.setMaximumSize(new Dimension(Integer.MAX_VALUE, head.getPreferredSize().height));
        list.add(head);
        for (Entry e : entries) {
            JComponent row = row(e);
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
            list.add(row);
            list.add(Box.createVerticalStrut(6));
        }
    }

    private JComponent row(Entry e) {
        Task t = e.task();
        Widgets.RoundedPanel row = new Widgets.RoundedPanel(new BorderLayout(14, 0)).accent(UiUtil.priorityColor(t.getPriority())).arc(12).pad(10, 18, 10, 14).hoverable();
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel title = new JLabel(t.getTitle());
        title.setFont(Theme.font(Font.BOLD, 13.5f));
        title.setForeground(e.done() ? Theme.MUTED : Theme.TEXT);
        String meta = (t.getType() == null ? "" : t.getType().getName()) + (t.getProject() == null ? "" : "  ·  " + t.getProject().getName());
        JLabel metaL = new JLabel(meta);
        metaL.setFont(Theme.font(Font.PLAIN, 11.5f));
        metaL.setForeground(Theme.MUTED);
        text.add(title);
        text.add(Box.createVerticalStrut(2));
        text.add(metaL);
        row.add(text, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);
        JLabel when = new JLabel(whenText(e.day()));
        when.setFont(Theme.font(Font.PLAIN, 12f));
        when.setForeground(e.day().isBefore(LocalDate.now()) && !e.done() ? UiUtil.priorityColor(Priority.HIGH) : Theme.MUTED);
        right.add(when);
        JLabel dur = new JLabel(UiUtil.duration(t.getEstimatedMinutes()));
        dur.setFont(Theme.font(Font.PLAIN, 12f));
        dur.setForeground(Theme.MUTED);
        right.add(dur);
        if (!t.getSubtasks().isEmpty()) {
            long d = t.getSubtasks().stream().filter(Subtask::isCompleted).count();
            right.add(new Widgets.MiniBar((int) d, t.getSubtasks().size()));
            JLabel sub = new JLabel(t.subtaskProgress());
            sub.setFont(Theme.font(Font.PLAIN, 11.5f));
            sub.setForeground(Theme.MUTED);
            right.add(sub);
        }
        if (t instanceof RecurringTask r) right.add(Widgets.Pill.colored(r.getRule().toString(), new Color(0x7C6BF0)));
        right.add(Widgets.Pill.priority(t.getPriority()));
        if (e.done()) right.add(Widgets.Pill.colored("Completed", new Color(0x22A06B)));
        else {
            Widgets.DoneButton b = new Widgets.DoneButton();
            b.addActionListener(ev -> TaskActions.markDone(ctx, this, t, e.day()));
            right.add(b);
        }
        row.add(right, BorderLayout.EAST);

        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        row.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent ev) {
                if (SwingUtilities.isLeftMouseButton(ev)) TaskActions.open(ctx, t, e.day());
            }
        });
        UiUtil.onPopup(row, () -> TaskActions.popup(ctx, this, t, e.day()));
        return row;
    }

    private static String whenText(LocalDate d) {
        LocalDate today = LocalDate.now();
        if (d.equals(today)) return "Today";
        if (d.equals(today.plusDays(1))) return "Tomorrow";
        if (d.isBefore(today)) return "Overdue since " + d.format(DateTimeFormatter.ofPattern("d MMM"));
        return d.format(DateTimeFormatter.ofPattern("EEE, d MMM"));
    }

    private JComponent emptyState(boolean nothingAtAll) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setBorder(new EmptyBorder(70, 0, 20, 0));
        JComponent badge = Widgets.iconBadge("check", new Color(0x22A06B), 56);
        badge.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel a = new JLabel(nothingAtAll ? "Nothing is assigned to you yet" : "You're all caught up");
        a.setFont(Theme.font(Font.BOLD, 16f));
        a.setForeground(Theme.TEXT);
        a.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel b = new JLabel(nothingAtAll ? "Tasks that an administrator assigns to you will show up here." : "Every task assigned to you is done. Turn on “Show completed” to look back.");
        b.setFont(Theme.font(Font.PLAIN, 12.5f));
        b.setForeground(Theme.MUTED);
        b.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(badge); p.add(Box.createVerticalStrut(12)); p.add(a); p.add(Box.createVerticalStrut(4)); p.add(b);
        return p;
    }
}
