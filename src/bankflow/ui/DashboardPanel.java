package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import bankflow.service.TaskFilter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Home screen: greeting, key numbers, charts for today and the week ahead, tasks that need attention, recent activity. */
public class DashboardPanel extends JPanel implements Refreshable {
    private final AppContext ctx;
    private final Consumer<String> navigate;
    private final JPanel content = new UiUtil.WidthTrackingPanel(new GridBagLayout());

    public DashboardPanel(AppContext ctx, Consumer<String> navigate) {
        this.ctx = ctx;
        this.navigate = navigate;
        setLayout(new BorderLayout());
        setOpaque(false);
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(20, 24, 24, 24));
        JScrollPane sp = new JScrollPane(content);
        Widgets.thinScroll(sp);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(sp, BorderLayout.CENTER);
        refresh();
    }

    // ------------------------------------------------------------------ data
    private boolean isDone(Task t, LocalDate day) { return t.getStatusOn(day, ctx.db().todo()).equals(ctx.db().completed()); }

    @Override public void refresh() {
        content.removeAll();
        LocalDate today = LocalDate.now();
        TaskFilter all = new TaskFilter();
        List<Task> todays = ctx.tasks().tasksOn(today, all);
        long open = todays.stream().filter(t -> !isDone(t, today)).count();
        long done = todays.size() - open;
        long progress = todays.stream().filter(t -> t.getStatusOn(today, ctx.db().todo()).equals(ctx.db().inProgress())).count();
        long high = todays.stream().filter(t -> t.getPriority() == Priority.HIGH && !isDone(t, today)).count();
        TaskFilter mine = new TaskFilter();
        mine.setOnlyMine(true); mine.setCurrentUser(ctx.user());
        long myOpen = ctx.tasks().tasksOn(today, mine).stream().filter(t -> !isDone(t, today)).count();

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.gridy = 0; c.weightx = 1; c.fill = GridBagConstraints.BOTH; c.gridwidth = 6;
        c.insets = new Insets(0, 0, 16, 0);
        content.add(banner(todays.size(), open, high, myOpen), c);

        // KPI row
        c.gridy++; c.gridwidth = 1; c.weightx = 1; c.insets = new Insets(0, 0, 16, 12);
        String pct = todays.isEmpty() ? "-" : Math.round(100.0 * done / todays.size()) + "%";
        content.add(kpi("Tasks today", String.valueOf(todays.size()), open + " still open", Theme.ACCENT, "dashboard"), c);
        c.gridx = 1; content.add(kpi("In progress", String.valueOf(progress), "being worked on now", new Color(0x3B82F6), "kanban"), c);
        c.gridx = 2; content.add(kpi("Completed", String.valueOf(done), pct + " of today", new Color(0x22A06B), "check"), c);
        c.gridx = 3; c.insets = new Insets(0, 0, 16, 0);
        content.add(kpi("High priority open", String.valueOf(high), "need attention first", UiUtil.priorityColor(Priority.HIGH), "alert"), c);

        // charts row
        c.gridx = 0; c.gridy++; c.gridwidth = 2; c.weightx = 1.15; c.insets = new Insets(0, 0, 16, 12);
        content.add(card("Today by status", "How the day is going", statusDonut(todays, today)), c);
        c.gridx = 2; c.gridwidth = 1; c.weightx = 1.2;
        content.add(card("Next 7 days", "Tasks scheduled per day", weekColumns(today)), c);
        c.gridx = 3; c.weightx = 1; c.insets = new Insets(0, 0, 16, 0);
        content.add(card("Open work by person", "Unfinished tasks per team member", memberBars(today)), c);

        // lists row
        c.gridx = 0; c.gridy++; c.gridwidth = 2; c.weightx = 1.5; c.insets = new Insets(0, 0, 0, 12);
        content.add(card("Needs attention", "High priority tasks that are not finished", attentionList(today)), c);
        c.gridx = 2; c.gridwidth = 2; c.weightx = 1.2; c.insets = new Insets(0, 0, 0, 0);
        content.add(card("Recent activity", "Latest changes in the workspace", activityList()), c);

        // keeps the content at the top when the window is taller than the content
        c.gridx = 0; c.gridy++; c.gridwidth = 4; c.weighty = 1; c.insets = new Insets(0, 0, 0, 0);
        content.add(Box.createVerticalGlue(), c);
        content.revalidate();
        content.repaint();
    }

    // ------------------------------------------------------------------ banner
    private JComponent banner(int total, long open, long high, long myOpen) {
        JPanel p = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                Shape clip = new java.awt.geom.RoundRectangle2D.Float(0, 0, w, h, 20, 20);
                g2.setClip(clip);
                Color a = Theme.isDark() ? new Color(0x0F2A3F) : Theme.NAVY;
                Color b = Theme.isDark() ? new Color(0x0F5E57) : Theme.ACCENT;
                g2.setPaint(new GradientPaint(0, 0, a, w, h, b));
                g2.fillRect(0, 0, w, h);
                // decoration: big soft circles and rising bars with a gold coin
                g2.setColor(new Color(255, 255, 255, 12));
                g2.fillOval(w - 330, -120, 380, 380);
                g2.setColor(new Color(255, 255, 255, 10));
                g2.fillOval(w - 120, h - 90, 220, 220);
                int bx = w - 250, base = h - 24;
                int[] hs = {34, 58, 86, 118};
                for (int i = 0; i < hs.length; i++) {
                    g2.setPaint(new GradientPaint(0, base - hs[i], new Color(255, 255, 255, 70), 0, base, new Color(255, 255, 255, 12)));
                    g2.fillRoundRect(bx + i * 44, base - hs[i], 30, hs[i], 10, 10);
                }
                g2.setColor(Theme.GOLD);
                g2.fillOval(bx + 3 * 44 + 2, base - hs[3] - 38, 26, 26);
                g2.setColor(new Color(255, 255, 255, 120));
                g2.setStroke(new BasicStroke(2f));
                g2.drawArc(bx + 3 * 44 + 7, base - hs[3] - 33, 16, 16, 40, 200);
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(22, 26, 22, 26));
        p.setPreferredSize(new Dimension(10, 138));

        LocalTime now = LocalTime.now();
        String greet = now.isBefore(LocalTime.NOON) ? "Good morning" : now.isBefore(LocalTime.of(18, 0)) ? "Good afternoon" : "Good evening";
        JLabel title = new JLabel(greet + ", " + ctx.user().getFullName().split(" ")[0]);
        title.setFont(Theme.font(Font.BOLD, 26f));
        title.setForeground(Color.WHITE);
        String sentence = total == 0 ? "Nothing is scheduled for today. A good moment to plan ahead."
                : "You have " + open + " open task" + (open == 1 ? "" : "s") + " today"
                + (high > 0 ? ", " + high + " of them high priority." : ".")
                + (myOpen > 0 ? "  " + myOpen + " assigned to you." : "");
        JLabel sub = new JLabel(sentence);
        sub.setFont(Theme.font(Font.PLAIN, 13.5f));
        sub.setForeground(new Color(255, 255, 255, 215));
        JLabel date = new JLabel(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")).toUpperCase());
        date.setFont(Theme.font(Font.BOLD, 11f));
        date.setForeground(new Color(255, 255, 255, 150));

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(date); text.add(Box.createVerticalStrut(4)); text.add(title); text.add(Box.createVerticalStrut(4)); text.add(sub);
        text.add(Box.createVerticalStrut(14));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.setOpaque(false);
        buttons.setAlignmentX(Component.LEFT_ALIGNMENT);
        Widgets.AppButton add = new Widgets.AppButton("+ New task");
        add.addActionListener(e -> TaskActions.open(ctx, null, LocalDate.now()));
        Widgets.AppButton board = new Widgets.AppButton("Open today's board").kind(Widgets.Kind.SIDEBAR);
        board.addActionListener(e -> navigate.accept("Kanban Board"));
        buttons.add(add); buttons.add(board);
        for (JComponent x : new JComponent[]{date, title, sub}) x.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(buttons);
        p.add(text, BorderLayout.CENTER);
        return p;
    }

    // ------------------------------------------------------------------ cards
    private JComponent kpi(String label, String value, String hint, Color color, String icon) {
        Widgets.RoundedPanel p = new Widgets.RoundedPanel(new BorderLayout(14, 0)).arc(16).pad(14, 16, 14, 16);
        JComponent badge = Widgets.iconBadge(icon, color, 44);
        p.add(badge, BorderLayout.WEST);
        JLabel num = new JLabel(value);
        num.setFont(Theme.font(Font.BOLD, 26f));
        num.setForeground(Theme.TEXT);
        JLabel l = new JLabel(label);
        l.setFont(Theme.font(Font.BOLD, 12.5f));
        l.setForeground(Theme.TEXT);
        JLabel h = new JLabel(hint);
        h.setFont(Theme.font(Font.PLAIN, 11.5f));
        h.setForeground(Theme.MUTED);
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.add(num); box.add(l); box.add(h);
        p.add(box, BorderLayout.CENTER);
        return p;
    }

    private JComponent card(String title, String subtitle, JComponent body) {
        Widgets.RoundedPanel p = new Widgets.RoundedPanel(new BorderLayout(0, 10)).arc(16).pad(16, 18, 16, 18);
        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(title);
        t.setFont(Theme.font(Font.BOLD, 14.5f));
        t.setForeground(Theme.TEXT);
        JLabel s = new JLabel(subtitle);
        s.setFont(Theme.font(Font.PLAIN, 11.5f));
        s.setForeground(Theme.MUTED);
        head.add(t); head.add(s);
        p.add(head, BorderLayout.NORTH);
        p.add(body, BorderLayout.CENTER);
        return p;
    }

    private JComponent statusDonut(List<Task> todays, LocalDate today) {
        List<Charts.Slice> slices = new ArrayList<>();
        for (Status s : ctx.db().getStatuses()) {
            long n = todays.stream().filter(t -> t.getStatusOn(today, ctx.db().todo()).equals(s)).count();
            slices.add(new Charts.Slice(s.getName(), n, Theme.statusColor(ctx.db(), s)));
        }
        return new Charts.Donut(slices, String.valueOf(todays.size()), "tasks today");
    }

    private JComponent weekColumns(LocalDate today) {
        List<String> labels = new ArrayList<>();
        List<Integer> values = new ArrayList<>();
        TaskFilter all = new TaskFilter();
        for (int i = 0; i < 7; i++) {
            LocalDate d = today.plusDays(i);
            labels.add(i == 0 ? "Today" : d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
            values.add(ctx.tasks().tasksOn(d, all).size());
        }
        return new Charts.Columns(labels, values, 0);
    }

    private JComponent memberBars(LocalDate today) {
        Map<User, Integer> open = new LinkedHashMap<>();
        for (User u : ctx.db().getUsers()) if (u.isActive() && !u.isAdmin()) open.put(u, 0);
        for (Task t : ctx.db().getTasks()) {
            LocalDate d = t.getNextDate(today);
            if (d == null || isDone(t, d)) continue;
            for (TeamMember m : t.getAssignees()) open.merge(m, 1, Integer::sum);
        }
        List<Charts.Slice> rows = new ArrayList<>();
        open.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(5)
                .forEach(e -> rows.add(new Charts.Slice(e.getKey().getFullName(), e.getValue(), Widgets.avatarColor(e.getKey()))));
        if (rows.isEmpty()) return emptyNote("No team members yet.");
        return new Charts.HBars(rows);
    }

    private JComponent emptyNote(String text) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setForeground(Theme.FAINT);
        l.setFont(Theme.font(Font.ITALIC, 12.5f));
        l.setBorder(new EmptyBorder(30, 0, 30, 0));
        return l;
    }

    // ------------------------------------------------------------------ lists
    private JComponent attentionList(LocalDate today) {
        record Row(Task task, LocalDate day) { }
        List<Row> rows = new ArrayList<>();
        for (Task t : ctx.db().getTasks()) {
            if (t.getPriority() != Priority.HIGH) continue;
            LocalDate d = t.getNextDate(today);
            if (d == null || isDone(t, d)) continue;
            rows.add(new Row(t, d));
        }
        rows.sort(Comparator.comparing(Row::day).thenComparing(r -> r.task().getTitle()));
        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        if (rows.isEmpty()) return emptyNote("Nothing urgent. Nice work!");
        for (Row r : rows.stream().limit(5).toList()) {
            JPanel row = new JPanel(new BorderLayout(12, 0));
            row.setOpaque(false);
            row.setBorder(new EmptyBorder(8, 8, 8, 8));
            row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
            row.add(new Widgets.Dot(UiUtil.priorityColor(r.task().getPriority())), BorderLayout.WEST);
            JPanel mid = new JPanel();
            mid.setOpaque(false);
            mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
            JLabel t = new JLabel(r.task().getTitle());
            t.setFont(Theme.font(Font.BOLD, 13f));
            t.setForeground(Theme.TEXT);
            String sub = (r.task().getProject() == null ? "No project" : r.task().getProject().getName()) + "  ·  " + UiUtil.duration(r.task().getEstimatedMinutes());
            JLabel s = new JLabel(sub);
            s.setFont(Theme.font(Font.PLAIN, 11.5f));
            s.setForeground(Theme.MUTED);
            mid.add(t); mid.add(s);
            row.add(mid, BorderLayout.CENTER);
            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            right.setOpaque(false);
            right.add(new Widgets.AvatarStack(r.task().getAssignees(), 22));
            String when = r.day().equals(today) ? "Today" : r.day().equals(today.plusDays(1)) ? "Tomorrow" : r.day().format(DateTimeFormatter.ofPattern("d MMM"));
            right.add(Widgets.Pill.colored(when, r.day().equals(today) ? UiUtil.priorityColor(Priority.HIGH) : Theme.MUTED));
            row.add(right, BorderLayout.EAST);
            row.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { TaskActions.open(ctx, r.task(), r.day()); }
                @Override public void mouseEntered(MouseEvent e) { row.setOpaque(true); row.setBackground(Theme.HOVER); row.repaint(); }
                @Override public void mouseExited(MouseEvent e) { row.setOpaque(false); row.repaint(); }
            });
            list.add(row);
        }
        return list;
    }

    private JComponent activityList() {
        List<HistoryEntry> latest = ctx.db().getHistory().stream()
                .sorted(Comparator.comparing(HistoryEntry::getTimestamp).reversed()).limit(6).toList();
        if (latest.isEmpty()) return emptyNote("No activity yet.");
        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        for (HistoryEntry h : latest) {
            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setOpaque(false);
            row.setBorder(new EmptyBorder(6, 2, 6, 2));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
            JComponent who = h.getUser() == null ? gear() : new Widgets.AvatarIcon(h.getUser(), 28);
            row.add(who, BorderLayout.WEST);
            String task = h.getTask() == null ? "" : h.getTask().getTitle();
            JLabel text = new JLabel("<html><b>" + esc(h.getUserName()) + "</b> " + esc(h.getAction().toLowerCase())
                    + (task.isEmpty() ? "" : " <span style='color:#" + hex(Theme.MUTED) + "'>" + esc(shorten(task, 34)) + "</span>") + "</html>");
            text.setFont(Theme.font(Font.PLAIN, 12.5f));
            text.setForeground(Theme.TEXT);
            row.add(text, BorderLayout.CENTER);
            JLabel ago = new JLabel(ago(h.getTimestamp()));
            ago.setFont(Theme.font(Font.PLAIN, 11f));
            ago.setForeground(Theme.FAINT);
            row.add(ago, BorderLayout.EAST);
            list.add(row);
        }
        return list;
    }

    private JComponent gear() {
        return new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(32, 32); }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.ACCENT_SOFT);
                g2.fillOval(2, 2, 28, 28);
                g2.setColor(Theme.ACCENT);
                g2.setFont(Theme.font(Font.BOLD, 11f));
                g2.drawString("SYS", 7, 20);
                g2.dispose();
            }
        };
    }

    private static String hex(Color c) { return String.format("%06x", c.getRGB() & 0xFFFFFF); }
    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
    private static String shorten(String s, int n) { return s.length() <= n ? s : s.substring(0, n - 1) + "…"; }

    static String ago(LocalDateTime t) {
        long min = Math.max(0, Duration.between(t, LocalDateTime.now()).toMinutes());
        if (min < 1) return "just now";
        if (min < 60) return min + " min ago";
        if (min < 24 * 60) return (min / 60) + " h ago";
        if (min < 48 * 60) return "yesterday";
        return (min / (24 * 60)) + " days ago";
    }
}
