package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import bankflow.service.TaskFilter;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Daily Kanban board: one column per status. Drag cards between columns. */
public class KanbanPanel extends JPanel implements Refreshable {
    private final AppContext ctx;
    private final FilterBar filterBar;
    private LocalDate day = LocalDate.now();
    private final JPanel headerHolder = new JPanel(new BorderLayout());
    private final JPanel stats = new JPanel(new GridLayout(1, 4, 12, 0));
    private final JPanel board = new JPanel(new GridLayout(1, 0, 12, 0));

    public KanbanPanel(AppContext ctx, FilterBar filterBar) {
        this.ctx = ctx;
        this.filterBar = filterBar;
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);
        setBorder(new EmptyBorder(18, 22, 18, 22));
        headerHolder.setOpaque(false); stats.setOpaque(false); board.setOpaque(false);
        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setOpaque(false);
        top.add(headerHolder, BorderLayout.NORTH);
        top.add(stats, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);
        add(board, BorderLayout.CENTER);

        bind("ctrl LEFT", () -> shift(-1)); bind("ctrl RIGHT", () -> shift(1)); bind("ctrl T", this::goToday);
        refresh();
    }

    private void bind(String key, Runnable r) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() { public void actionPerformed(ActionEvent e) { r.run(); } });
    }

    private void shift(int days) { day = day.plusDays(days); refresh(); }
    private void goToday() { day = LocalDate.now(); refresh(); }

    private JPanel buildHeader() {
        Widgets.AppButton prev = new Widgets.AppButton("\u25C0"), next = new Widgets.AppButton("\u25B6"), today = new Widgets.AppButton("Today");
        prev.setToolTipText("Previous day (Ctrl+Left)"); next.setToolTipText("Next day (Ctrl+Right)"); today.setToolTipText("Go to today (Ctrl+T)");
        prev.addActionListener(e -> shift(-1)); next.addActionListener(e -> shift(1)); today.addActionListener(e -> goToday());
        Widgets.AppButton add = new Widgets.AppButton("+ New Task").primary();
        add.addActionListener(e -> TaskActions.open(ctx, null, day));
        String sub = day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")) + (day.equals(LocalDate.now()) ? "  \u00B7  today" : "");
        return Widgets.header("Daily Board", sub, Widgets.buttonRow(prev, today, next, Box.createHorizontalStrut(10), add));
    }

    private JComponent stat(String label, int value, Color color, String icon) {
        Widgets.RoundedPanel p = new Widgets.RoundedPanel(new BorderLayout(12, 0)).arc(14).pad(10, 14, 10, 14);
        p.add(Widgets.iconBadge(icon, color, 38), BorderLayout.WEST);
        JLabel num = new JLabel(String.valueOf(value));
        num.setFont(Theme.font(Font.BOLD, 20f));
        num.setForeground(Theme.TEXT);
        JLabel l = new JLabel(label);
        l.setFont(Theme.font(Font.PLAIN, 12f));
        l.setForeground(Theme.MUTED);
        JPanel c = new JPanel(new BorderLayout());
        c.setOpaque(false);
        c.add(num, BorderLayout.CENTER); c.add(l, BorderLayout.SOUTH);
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    @Override public void refresh() {
        headerHolder.removeAll();
        headerHolder.add(buildHeader(), BorderLayout.CENTER);
        board.removeAll();
        stats.removeAll();
        TaskFilter filter = filterBar.getFilter();
        boolean hideDone = filter.isHideCompleted();
        filter.setHideCompleted(false);
        List<Task> tasks = ctx.tasks().tasksOn(day, filter);   // everything, so the counters below stay correct
        Status todo = ctx.db().todo();
        long inProgress = tasks.stream().filter(t -> t.getStatusOn(day, todo).equals(ctx.db().inProgress())).count();
        long completed = tasks.stream().filter(t -> t.getStatusOn(day, todo).equals(ctx.db().completed())).count();
        long high = tasks.stream().filter(t -> t.getPriority() == Priority.HIGH && !t.getStatusOn(day, todo).equals(ctx.db().completed())).count();
        stats.add(stat("Tasks on this day", tasks.size(), Theme.ACCENT, "dashboard"));
        stats.add(stat("In progress", (int) inProgress, new Color(0x3B82F6), "kanban"));
        stats.add(stat("Completed", (int) completed, new Color(0x22A06B), "check"));
        stats.add(stat("High priority open", (int) high, UiUtil.priorityColor(Priority.HIGH), "alert"));
        for (Status s : ctx.db().getStatuses()) {
            if (hideDone && s.equals(ctx.db().completed())) continue;   // finished tasks disappear from the board
            List<Task> inColumn = tasks.stream().filter(t -> t.getStatusOn(day, todo).equals(s)).toList();
            board.add(column(s, inColumn));
        }
        headerHolder.revalidate(); stats.revalidate(); board.revalidate();
        headerHolder.repaint(); stats.repaint(); board.repaint();
    }

    private JPanel column(Status s, List<Task> tasks) {
        Widgets.RoundedPanel column = new Widgets.RoundedPanel(new BorderLayout()).fill(Theme.COLUMN).line(null).shadow(false).arc(14).topAccent(Theme.statusColor(ctx.db(), s));
        JPanel head = new JPanel(new BorderLayout(8, 0));
        head.setOpaque(false);
        head.setBorder(new EmptyBorder(12, 14, 8, 14));
        JPanel nameBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        nameBox.setOpaque(false);
        nameBox.add(new Widgets.Dot(Theme.statusColor(ctx.db(), s)));
        JLabel name = new JLabel(s.getName());
        name.setFont(Theme.font(Font.BOLD, 13.5f));
        nameBox.add(name);
        head.add(nameBox, BorderLayout.WEST);
        JPanel cnt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        cnt.setOpaque(false);
        cnt.add(new Widgets.Pill(String.valueOf(tasks.size()), Theme.MUTED, Theme.CARD));
        head.add(cnt, BorderLayout.EAST);
        column.add(head, BorderLayout.NORTH);

        JPanel cards = new JPanel();
        cards.setLayout(new BoxLayout(cards, BoxLayout.Y_AXIS));
        cards.setOpaque(false);
        for (Task t : tasks) {
            TaskCard card = new TaskCard(ctx, t, day);
            card.setAlignmentX(Component.LEFT_ALIGNMENT);
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height));
            UiUtil.makeDraggable(card, () -> UiUtil.Payload.encode(t, day), column);
            UiUtil.onDoubleClick(card, () -> TaskActions.open(ctx, t, day));
            UiUtil.onPopup(card, () -> TaskActions.popup(ctx, this, t, day));
            cards.add(card);
            cards.add(Box.createVerticalStrut(4));
        }
        if (tasks.isEmpty()) {
            JLabel empty = new JLabel("Drop tasks here", SwingConstants.CENTER);
            empty.setForeground(Theme.FAINT);
            empty.setFont(Theme.font(Font.ITALIC, 12.5f));
            empty.setAlignmentX(Component.LEFT_ALIGNMENT);
            empty.setBorder(new EmptyBorder(30, 0, 30, 0));
            empty.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
            cards.add(empty);
        }
        JPanel holder = new UiUtil.WidthTrackingPanel(new BorderLayout());
        holder.setOpaque(false);
        holder.setBorder(new EmptyBorder(0, 10, 8, 10));
        holder.add(cards, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(holder);
        Widgets.thinScroll(sp);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getViewport().setOpaque(false);
        sp.setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        column.add(sp, BorderLayout.CENTER);

        UiUtil.makeDropTarget(column, p -> {
            Task t = ctx.db().findTask(p.taskId());
            if (t != null) TaskActions.changeStatus(ctx, this, t, p.day(), s);
        });
        return column;
    }
}
