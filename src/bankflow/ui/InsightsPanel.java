package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import bankflow.service.Analytics;
import bankflow.service.export.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Data visualisation page: throughput trend, activity heat map, workload per person and effort per project. */
public class InsightsPanel extends JPanel implements Refreshable {
    private final AppContext ctx;
    private final JPanel content = new UiUtil.WidthTrackingPanel(new GridBagLayout());
    private final JPanel headerHolder = new JPanel(new BorderLayout());

    public InsightsPanel(AppContext ctx) {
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

    @Override public void refresh() {
        var db = ctx.db();
        LocalDate today = LocalDate.now();

        headerHolder.removeAll();
        Widgets.AppButton export = new Widgets.AppButton("Export");
        export.addActionListener(e -> exportMenu().show(export, 0, export.getHeight()));
        headerHolder.add(Widgets.header("Insights", "How the team's work flows, calculated from the audit trail", Widgets.buttonRow(export)), BorderLayout.CENTER);

        content.removeAll();
        List<Analytics.Completion> comps = Analytics.completions(db);
        List<java.time.LocalDateTime> created = Analytics.creations(db);
        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        long doneWeek = comps.stream().filter(c -> !c.at().toLocalDate().isBefore(weekStart)).count();
        long createdWeek = created.stream().filter(c -> !c.toLocalDate().isBefore(weekStart)).count();
        long done14 = comps.stream().filter(c -> !c.at().toLocalDate().isBefore(today.minusDays(13))).count();
        List<Task> oneTime = db.getTasks().stream().filter(t -> !t.isRecurring()).toList();
        long finished = oneTime.stream().filter(t -> Analytics.isDone(db, t)).count();
        String rate = oneTime.isEmpty() ? "-" : Math.round(100.0 * finished / oneTime.size()) + "%";

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.gridy = 0; c.gridwidth = 4; c.weightx = 1; c.weighty = 0; c.fill = GridBagConstraints.BOTH; c.insets = new Insets(0, 0, 16, 0);
        content.add(Cards.row(
                Cards.kpi("Done this week", String.valueOf(doneWeek), "since Monday", new Color(0x22A06B), "check"),
                Cards.kpi("Created this week", String.valueOf(createdWeek), "new tasks", Theme.ACCENT, "dashboard"),
                Cards.kpi("Throughput", String.format("%.1f", done14 / 14.0), "tasks done per day (14 days)", new Color(0x3B82F6), "kanban"),
                Cards.kpi("Completion rate", rate, finished + " of " + oneTime.size() + " one-time tasks", new Color(0x7C6BF0), "calendar")), c);

        c.gridx = 0; c.gridy++; c.gridwidth = 3; c.weightx = 2.2; c.insets = new Insets(0, 0, 16, 12);
        content.add(Cards.card("Throughput, last 28 days", "Tasks finished and created in the 7 days up to each date. Hover for the numbers.", throughput(comps, created, today)), c);
        c.gridx = 3; c.gridwidth = 1; c.weightx = 1; c.insets = new Insets(0, 0, 16, 0);
        content.add(Cards.card("Effort by project", "Estimated hours planned", projectBars()), c);

        c.gridx = 0; c.gridy++; c.gridwidth = 2; c.weightx = 1.4; c.insets = new Insets(0, 0, 0, 12);
        content.add(Cards.card("Activity, last 12 weeks", "Every change in the audit trail, one square per day", heatmap(today)), c);
        c.gridx = 2; c.gridwidth = 2; c.weightx = 1.4; c.insets = new Insets(0, 0, 0, 0);
        content.add(Cards.card("Workload by person", "Tasks per team member and status", workload(today)), c);

        c.gridx = 0; c.gridy++; c.gridwidth = 4; c.weighty = 1; c.insets = new Insets(0, 0, 0, 0);
        content.add(Box.createVerticalGlue(), c);
        headerHolder.revalidate(); headerHolder.repaint(); content.revalidate(); content.repaint();
    }

    private JComponent throughput(List<Analytics.Completion> comps, List<java.time.LocalDateTime> created, LocalDate today) {
        LocalDate from = today.minusDays(27);
        Map<LocalDate, Integer> done = Analytics.rollingSum(Analytics.perDay(comps.stream().map(Analytics.Completion::at).toList(), from.minusDays(6), today), from, 7);
        Map<LocalDate, Integer> made = Analytics.rollingSum(Analytics.perDay(created, from.minusDays(6), today), from, 7);
        List<String> labels = new ArrayList<>();
        DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM");
        for (LocalDate d : done.keySet()) labels.add(d.format(f));
        List<Double> a = done.values().stream().map(Integer::doubleValue).toList();
        List<Double> b = made.values().stream().map(Integer::doubleValue).toList();
        return new Charts.LineChart(labels, List.of(new Charts.Series("Finished", a, new Color(0x22A06B), false), new Charts.Series("Created", b, new Color(0x7C6BF0), true)), "tasks");
    }

    private JComponent projectBars() {
        Map<String, Integer> minutes = Analytics.sumBy(ctx.db().getTasks(), t -> t.getProject() == null ? "(none)" : t.getProject().getName(), Task::getEstimatedMinutes);
        Color[] palette = {Theme.ACCENT, new Color(0x3B82F6), new Color(0x7C6BF0), Theme.GOLD, new Color(0xE0679A)};
        List<Charts.Slice> rows = new ArrayList<>();
        int i = 0;
        for (var e : Analytics.top(minutes, 5)) rows.add(new Charts.Slice(e.getKey(), Math.round(e.getValue() / 60.0), palette[i++ % palette.length]));
        return new Charts.HBars(rows);
    }

    private JComponent heatmap(LocalDate today) {
        int weeks = 12;
        LocalDate firstMonday = today.with(DayOfWeek.MONDAY).minusWeeks(weeks - 1);
        Map<LocalDate, Integer> perDay = Analytics.perDay(Analytics.activity(ctx.db()), firstMonday, today);
        int[][] grid = new int[7][weeks];
        List<String> cols = new ArrayList<>();
        DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM");
        for (int w = 0; w < weeks; w++) {
            cols.add(firstMonday.plusWeeks(w).format(f));
            for (int r = 0; r < 7; r++) {
                LocalDate d = firstMonday.plusWeeks(w).plusDays(r);
                grid[r][w] = d.isAfter(today) ? -1 : perDay.getOrDefault(d, 0);
            }
        }
        List<String> rows = new ArrayList<>();
        for (DayOfWeek d : DayOfWeek.values()) rows.add(d.getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
        return new Charts.Heatmap(grid, rows, cols, (r, col) -> {
            LocalDate d = firstMonday.plusWeeks(col).plusDays(r);
            int n = grid[r][col];
            return "<html><b>" + d.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy")) + "</b><br>" + Math.max(0, n) + " change" + (n == 1 ? "" : "s") + "</html>";
        });
    }

    private JComponent workload(LocalDate today) {
        var db = ctx.db();
        List<Charts.StackRow> rows = new ArrayList<>();
        for (User u : db.getUsers()) {
            if (!(u instanceof TeamMember m) || !m.isActive()) continue;
            List<Task> mine = db.getTasks().stream().filter(t -> t.getAssignees().contains(m)).toList();
            if (mine.isEmpty()) continue;
            Map<Status, Long> byStatus = Analytics.countBy(mine, t -> t.getStatusOn(today, db.todo()));
            List<Charts.Slice> parts = new ArrayList<>();
            for (Status s : db.getStatuses()) parts.add(new Charts.Slice(s.getName(), byStatus.getOrDefault(s, 0L), Theme.statusColor(db, s)));
            rows.add(new Charts.StackRow(m.getFullName(), parts));
        }
        return new Charts.StackedBars(rows);
    }

    // ------------------------------------------------------------------ export
    private JPopupMenu exportMenu() {
        JPopupMenu m = new JPopupMenu();
        for (ReportExporter ex : ExportService.EXPORTERS) {
            JMenuItem it = new JMenuItem("Task list as " + ex.name() + "...");
            it.addActionListener(e -> exportTasks(ex));
            m.add(it);
        }
        m.addSeparator();
        JMenuItem png = new JMenuItem("This page as an image (PNG)...");
        png.addActionListener(e -> exportImage());
        m.add(png);
        return m;
    }

    private void exportTasks(ReportExporter ex) {
        Path file = choose("bankflow-tasks." + ex.extension());
        if (file == null) return;
        List<TaskRow> rows = ExportService.snapshot(ctx.db(), LocalDate.now());     // copied on the UI thread ...
        ExportService.exportAsync(rows, ex, file).whenComplete((p, err) -> SwingUtilities.invokeLater(() -> done(p, err)));   // ... written on a worker thread
        ctx.toast("Exporting " + rows.size() + " tasks in the background...");
    }

    private void exportImage() {
        Path file = choose("bankflow-insights.png");
        if (file == null) return;
        boolean old = Charts.ANIMATE;
        Charts.ANIMATE = false;                       // paint the final state, not the first frame of the animation
        refresh();
        Dimension d = content.getPreferredSize();
        d.width = Math.max(d.width, 1100);
        content.setSize(d);
        layoutAll(content);
        BufferedImage img = new BufferedImage(d.width, d.height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Theme.BG);
        g.fillRect(0, 0, d.width, d.height);
        content.paint(g);
        g.dispose();
        Charts.ANIMATE = old;
        refresh();
        ExportService.writePngAsync(img, file).whenComplete((p, err) -> SwingUtilities.invokeLater(() -> done(p, err)));
    }

    private static void layoutAll(Container c) {
        c.doLayout();
        for (Component x : c.getComponents()) if (x instanceof Container k) layoutAll(k);
    }

    private void done(Path p, Throwable err) {
        if (err != null) {
            Throwable cause = err.getCause() != null ? err.getCause() : err;
            JOptionPane.showMessageDialog(this, cause.getMessage(), "Export failed", JOptionPane.ERROR_MESSAGE);
        } else ctx.toast("Saved " + p.getFileName());
    }

    private Path choose(String name) {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(name));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return null;
        return fc.getSelectedFile().toPath();
    }
}
