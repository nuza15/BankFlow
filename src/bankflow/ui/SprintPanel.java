package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import bankflow.service.Analytics;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/**
 * Scrum view: the current two-week sprint with its burndown chart, velocity of the last sprints and the sprint backlog.
 * Effort is the estimated duration of each task in hours.
 */
public class SprintPanel extends JPanel implements Refreshable {
    private final AppContext ctx;
    private final JPanel content = new UiUtil.WidthTrackingPanel(new GridBagLayout());
    private final JPanel headerHolder = new JPanel(new BorderLayout());
    private Sprint sprint = Sprint.of(LocalDate.now());

    public SprintPanel(AppContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout());
        setOpaque(false);
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(18, 24, 24, 24));
        headerHolder.setOpaque(false);
        headerHolder.setBorder(new EmptyBorder(18, 24, 0, 24));
        add(headerHolder, BorderLayout.NORTH);
        add(Cards.page(content), BorderLayout.CENTER);
        refresh();
    }

    private static String hours(double h) { return Math.abs(h - Math.rint(h)) < 0.05 ? (int) Math.rint(h) + " h" : String.format("%.1f h", h); }

    @Override public void refresh() {
        var db = ctx.db();
        LocalDate today = LocalDate.now();
        Sprint current = Sprint.of(today);
        boolean isCurrent = sprint.equals(current), isPast = sprint.end().isBefore(today);
        DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM");
        String when = sprint.start().format(f) + " – " + sprint.end().format(DateTimeFormatter.ofPattern("d MMM yyyy"))
                + (isCurrent ? "  ·  day " + (ChronoUnit.DAYS.between(sprint.start(), today) + 1) + " of " + sprint.length()
                + "  ·  " + (ChronoUnit.DAYS.between(today, sprint.end())) + " days left" : isPast ? "  ·  finished" : "  ·  upcoming");

        headerHolder.removeAll();
        Widgets.AppButton prev = new Widgets.AppButton("◀"), next = new Widgets.AppButton("▶"), now = new Widgets.AppButton("Current sprint");
        prev.setToolTipText("Previous sprint"); next.setToolTipText("Next sprint");
        prev.addActionListener(e -> { sprint = sprint.previous(); refresh(); });
        next.addActionListener(e -> { sprint = sprint.next(); refresh(); });
        now.addActionListener(e -> { sprint = Sprint.of(LocalDate.now()); refresh(); });
        headerHolder.add(Widgets.header(sprint.label(), when, Widgets.buttonRow(prev, now, next)), BorderLayout.CENTER);

        List<Task> scope = Analytics.sprintScope(db, sprint);
        double total = scope.stream().mapToDouble(Analytics::hours).sum();
        double done = scope.stream().filter(t -> Analytics.isDone(db, t)).mapToDouble(Analytics::hours).sum();
        double remaining = total - done;
        List<Analytics.BurnPoint> burn = Analytics.burndown(db, sprint, isPast ? sprint.end() : today);
        double idealToday = burn.stream().filter(b -> !b.day().isAfter(isPast ? sprint.end() : today)).reduce((x, y) -> y).map(Analytics.BurnPoint::ideal).orElse(total);
        double gap = remaining - idealToday;
        String statusText; Color statusColor;
        if (scope.isEmpty()) { statusText = "No scope"; statusColor = Theme.MUTED; }
        else if (isPast) { statusText = Math.round(100 * done / Math.max(total, 0.01)) + "% done"; statusColor = remaining <= 0.01 ? new Color(0x22A06B) : new Color(0xE0A030); }
        else if (!isCurrent) { statusText = "Planned"; statusColor = Theme.MUTED; }
        else if (gap > 0.5) { statusText = "Behind"; statusColor = UiUtil.priorityColor(Priority.HIGH); }
        else if (gap < -0.5) { statusText = "Ahead"; statusColor = new Color(0x22A06B); }
        else { statusText = "On track"; statusColor = new Color(0x22A06B); }
        String statusHint = scope.isEmpty() ? "no tasks planned" : isPast ? hours(remaining) + " not finished" : (gap > 0.5 ? hours(gap) + " behind the ideal line" : gap < -0.5 ? hours(-gap) + " ahead of the ideal line" : "close to the ideal line");

        content.removeAll();
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.gridy = 0; c.gridwidth = 4; c.weightx = 1; c.weighty = 0; c.fill = GridBagConstraints.BOTH; c.insets = new Insets(0, 0, 16, 0);
        content.add(Cards.row(
                Cards.kpi("Committed", hours(total), scope.size() + " tasks in the sprint", Theme.ACCENT, "dashboard"),
                Cards.kpi("Done", hours(done), scope.stream().filter(t -> Analytics.isDone(db, t)).count() + " tasks finished", new Color(0x22A06B), "check"),
                Cards.kpi("Remaining", hours(remaining), "still to do", new Color(0x3B82F6), "kanban"),
                Cards.kpi("Sprint health", statusText, statusHint, statusColor, "calendar")), c);

        c.gridx = 0; c.gridy++; c.gridwidth = 3; c.weightx = 2.2; c.insets = new Insets(0, 0, 16, 12);
        content.add(Cards.card("Burndown", "Effort still open at the end of each day. The dashed line is the ideal pace.", burndown(burn)), c);
        c.gridx = 3; c.gridwidth = 1; c.weightx = 1; c.insets = new Insets(0, 0, 16, 0);
        content.add(Cards.card("Velocity", velocitySubtitle(current), velocity(current)), c);

        c.gridx = 0; c.gridy++; c.gridwidth = 4; c.weightx = 1; c.insets = new Insets(0, 0, 0, 0);
        List<Status> statuses = db.getStatuses().stream().filter(s -> s.equals(db.todo()) || s.equals(db.inProgress()) || s.equals(db.completed())).toList();
        List<JComponent> columns = new ArrayList<>();
        for (Status s : statuses) {
            List<Task> col = scope.stream().filter(t -> t.getStatus().equals(s)).toList();
            columns.add(Cards.card(s.getName() + "  \u00B7  " + col.size(), hours(col.stream().mapToDouble(Analytics::hours).sum()), backlogList(col, s)));
        }
        content.add(Cards.row(columns.toArray(new JComponent[0])), c);
        c.gridx = 0; c.gridy++; c.gridwidth = 4; c.weighty = 1; c.insets = new Insets(0, 0, 0, 0);
        content.add(Box.createVerticalGlue(), c);
        headerHolder.revalidate(); headerHolder.repaint(); content.revalidate(); content.repaint();
    }

    private JComponent burndown(List<Analytics.BurnPoint> burn) {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM");
        List<String> labels = new ArrayList<>();
        List<Double> ideal = new ArrayList<>(), actual = new ArrayList<>();
        for (Analytics.BurnPoint b : burn) { labels.add(b.day().format(f)); ideal.add(b.ideal()); actual.add(b.actual()); }
        return new Charts.LineChart(labels, List.of(new Charts.Series("Remaining", actual, Theme.ACCENT, false), new Charts.Series("Ideal", ideal, Theme.MUTED, true)), "h");
    }

    private String velocitySubtitle(Sprint current) {
        var v = Analytics.velocity(ctx.db(), current, 6);
        double avg = v.entrySet().stream().filter(e -> !e.getKey().equals(current)).mapToDouble(Map.Entry::getValue).average().orElse(0);
        return "Hours finished per sprint  ·  average " + hours(avg);
    }

    private JComponent velocity(Sprint current) {
        var v = Analytics.velocity(ctx.db(), current, 6);
        List<String> labels = new ArrayList<>();
        List<Integer> values = new ArrayList<>();
        int hl = -1, idx = 0;
        for (var e : v.entrySet()) {
            labels.add("S" + e.getKey().number());
            values.add((int) Math.round(e.getValue()));
            if (e.getKey().equals(sprint)) hl = idx;
            idx++;
        }
        return new Charts.Columns(labels, values, hl);
    }

    private JComponent backlogList(List<Task> tasks, Status status) {
        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        boolean done = status.equals(ctx.db().completed());
        for (Task t : tasks) {
            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setOpaque(false);
            row.setBorder(new EmptyBorder(6, 0, 6, 0));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.add(new Widgets.Dot(UiUtil.priorityColor(t.getPriority())), BorderLayout.WEST);
            JPanel text = new JPanel();
            text.setOpaque(false);
            text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
            JLabel title = new JLabel(t.getTitle());
            title.setFont(Theme.font(Font.BOLD, 12.5f));
            title.setForeground(done ? Theme.MUTED : Theme.TEXT);
            JLabel meta = new JLabel(t.getDates().get(0).format(DateTimeFormatter.ofPattern("EEE d MMM")) + "  ·  " + hours(Analytics.hours(t)));
            meta.setFont(Theme.font(Font.PLAIN, 11f));
            meta.setForeground(Theme.MUTED);
            text.add(title); text.add(meta);
            row.add(text, BorderLayout.CENTER);
            JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            east.setOpaque(false);
            if (!done && ctx.user().canManage(t)) {
                Widgets.DoneButton b = new Widgets.DoneButton();
                b.addActionListener(e -> TaskActions.markDone(ctx, this, t, t.getDates().get(0)));
                east.add(b);
            }
            east.add(new Widgets.AvatarStack(t.getAssignees(), 22));
            row.add(east, BorderLayout.EAST);
            row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            UiUtil.onDoubleClick(row, () -> TaskActions.open(ctx, t, t.getDates().get(0)));
            row.setToolTipText("Double-click to open");
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
            list.add(row);
        }
        if (tasks.isEmpty()) {
            JLabel empty = new JLabel(done ? "Nothing finished yet" : "Nothing here");
            empty.setForeground(Theme.FAINT);
            empty.setFont(Theme.font(Font.ITALIC, 12.5f));
            empty.setBorder(new EmptyBorder(12, 0, 12, 0));
            list.add(empty);
        }
        return list;
    }
}
