package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Calendar with day, week and month views. Drag a task to another day to reschedule it. */
public class CalendarPanel extends JPanel implements Refreshable {
    private enum Mode { DAY, WEEK, MONTH }

    private final AppContext ctx;
    private final FilterBar filterBar;
    private LocalDate anchor = LocalDate.now();
    private Mode mode = Mode.WEEK;
    private final JPanel headerHolder = new JPanel(new BorderLayout());
    private final JPanel body = new JPanel(new BorderLayout());

    public CalendarPanel(AppContext ctx, FilterBar filterBar) {
        this.ctx = ctx;
        this.filterBar = filterBar;
        setLayout(new BorderLayout(0, 4));
        setOpaque(false);
        setBorder(new EmptyBorder(18, 22, 18, 22));
        headerHolder.setOpaque(false); body.setOpaque(false);
        add(headerHolder, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        bind("ctrl LEFT", () -> move(-1)); bind("ctrl RIGHT", () -> move(1)); bind("ctrl T", this::goToday);
        refresh();
    }

    private void bind(String key, Runnable r) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), "cal " + key);
        getActionMap().put("cal " + key, new AbstractAction() { public void actionPerformed(ActionEvent e) { r.run(); } });
    }

    private void goToday() { anchor = LocalDate.now(); refresh(); }

    private void move(int dir) {
        anchor = switch (mode) { case DAY -> anchor.plusDays(dir); case WEEK -> anchor.plusWeeks(dir); default -> anchor.plusMonths(dir); };
        refresh();
    }

    private JPanel buildHeader(String period) {
        Widgets.AppButton prev = new Widgets.AppButton("\u25C0"), next = new Widgets.AppButton("\u25B6"), today = new Widgets.AppButton("Today");
        prev.setToolTipText("Previous (Ctrl+Left)"); next.setToolTipText("Next (Ctrl+Right)"); today.setToolTipText("Go to today (Ctrl+T)");
        prev.addActionListener(e -> move(-1)); next.addActionListener(e -> move(1)); today.addActionListener(e -> goToday());
        JPanel seg = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        seg.setOpaque(false);
        ButtonGroup g = new ButtonGroup();
        for (Mode m : Mode.values()) {
            Widgets.AppToggle b = new Widgets.AppToggle(m.name().charAt(0) + m.name().substring(1).toLowerCase(), m == mode);
            b.addActionListener(e -> { mode = m; refresh(); });
            g.add(b); seg.add(b);
        }
        Widgets.AppButton add = new Widgets.AppButton("+ New Task").primary();
        add.addActionListener(e -> TaskActions.open(ctx, null, anchor));
        return Widgets.header("Calendar", period, Widgets.buttonRow(prev, today, next, Box.createHorizontalStrut(6), seg, Box.createHorizontalStrut(6), add));
    }

    @Override public void refresh() {
        body.removeAll();
        List<LocalDate> days = new ArrayList<>();
        int cols = 7;
        String period;
        switch (mode) {
            case DAY -> { days.add(anchor); cols = 1; period = anchor.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")); }
            case WEEK -> {
                LocalDate start = anchor.with(DayOfWeek.MONDAY);
                for (int i = 0; i < 7; i++) days.add(start.plusDays(i));
                period = start.format(DateTimeFormatter.ofPattern("d MMM")) + " \u2013 " + start.plusDays(6).format(DateTimeFormatter.ofPattern("d MMM yyyy"));
            }
            default -> {
                LocalDate first = anchor.withDayOfMonth(1);
                LocalDate start = first.minusDays(first.getDayOfWeek().getValue() - 1);
                int rows = (int) Math.ceil((first.getDayOfWeek().getValue() - 1 + first.lengthOfMonth()) / 7.0);
                for (int i = 0; i < rows * 7; i++) days.add(start.plusDays(i));
                period = anchor.format(DateTimeFormatter.ofPattern("MMMM yyyy"));
            }
        }
        headerHolder.removeAll();
        headerHolder.add(buildHeader(period), BorderLayout.CENTER);
        if (mode != Mode.DAY) {
            JPanel header = new JPanel(new GridLayout(1, 7, 6, 0));
            header.setOpaque(false);
            for (int i = 1; i <= 7; i++) {
                JLabel l = new JLabel(DayOfWeek.of(i).getDisplayName(TextStyle.SHORT, Locale.ENGLISH).toUpperCase(), SwingConstants.CENTER);
                l.setFont(Theme.font(Font.BOLD, 11f));
                l.setForeground(Theme.MUTED);
                header.add(l);
            }
            header.setBorder(new EmptyBorder(0, 0, 6, 0));
            body.add(header, BorderLayout.NORTH);
        }
        JPanel grid = new JPanel(new GridLayout(0, cols, 6, 6));
        grid.setOpaque(false);
        for (LocalDate d : days) grid.add(new DayCell(d));
        body.add(grid, BorderLayout.CENTER);
        headerHolder.revalidate(); body.revalidate();
        headerHolder.repaint(); body.repaint();
    }

    /** The day number; today is shown in a filled circle. */
    private static class DayNumber extends JLabel {
        private final boolean today;
        DayNumber(String text, boolean today, boolean dim) {
            super(text, SwingConstants.CENTER);
            this.today = today;
            setFont(Theme.font(today ? Font.BOLD : Font.PLAIN, 12.5f));
            setForeground(today ? Theme.ON_ACCENT : dim ? Theme.FAINT : Theme.TEXT);
            setBorder(new EmptyBorder(3, 8, 3, 8));
            setOpaque(false);
        }
        @Override protected void paintComponent(Graphics g) {
            if (today) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.ACCENT);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /** A task shown as a rounded chip. */
    private static class Chip extends JLabel {
        private final Color bar;
        Chip(String text, Color bar, Color bg, boolean done) {
            super(done ? "<html><s>" + text + "</s></html>" : text);
            this.bar = bar;
            setOpaque(false);
            setBackground(bg);
            setForeground(done ? Theme.MUTED : Theme.TEXT);
            setFont(Theme.font(Font.PLAIN, 11.5f));
            setBorder(new EmptyBorder(4, 10, 4, 6));
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(getBackground());
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
            g2.setColor(bar);
            g2.fillRoundRect(0, 3, 4, getHeight() - 6, 4, 4);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** One day of the calendar: lists its tasks, accepts dropped tasks, double-click adds a task. */
    private class DayCell extends Widgets.RoundedPanel {
        DayCell(LocalDate date) {
            super(new BorderLayout());
            shadow(false).arc(12);
            boolean today = date.equals(LocalDate.now());
            boolean other = mode == Mode.MONTH && date.getMonth() != anchor.getMonth();
            Color bg = today ? Theme.ACCENT_SOFT : other ? Theme.COLUMN : Theme.CARD;
            fill(bg).line(today ? Theme.ACCENT : Theme.BORDER);
            setBorder(new EmptyBorder(2, 2, 2, 2));

            String text = mode == Mode.MONTH ? (date.getDayOfMonth() == 1 ? date.format(DateTimeFormatter.ofPattern("d MMM")) : String.valueOf(date.getDayOfMonth()))
                    : date.format(DateTimeFormatter.ofPattern("EEE d MMM"));
            DayNumber num = new DayNumber(text, today, other);
            JPanel numRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
            numRow.setOpaque(false);
            numRow.add(num);
            add(numRow, BorderLayout.NORTH);

            JPanel chips = new JPanel();
            chips.setLayout(new BoxLayout(chips, BoxLayout.Y_AXIS));
            chips.setOpaque(false);
            chips.setBorder(new EmptyBorder(0, 4, 4, 4));
            for (Task t : ctx.tasks().tasksOn(date, filterBar.getFilter())) { chips.add(chip(t, date)); chips.add(Box.createVerticalStrut(3)); }
            JPanel holder = new UiUtil.WidthTrackingPanel(new BorderLayout());
            holder.setOpaque(false);
            holder.add(chips, BorderLayout.NORTH);
            JScrollPane sp = new JScrollPane(holder, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            Widgets.thinScroll(sp);
            sp.setOpaque(false);
            sp.getViewport().setOpaque(false);
            sp.getVerticalScrollBar().setUnitIncrement(12);
            add(sp, BorderLayout.CENTER);

            Runnable newTask = () -> TaskActions.open(ctx, null, date);
            for (Component c : new Component[]{this, numRow, holder, sp.getViewport()}) UiUtil.onDoubleClick(c, newTask);
            UiUtil.makeDropTarget(this, p -> drop(p, date));
        }

        private JLabel chip(Task t, LocalDate date) {
            boolean done = t.getStatusOn(date, ctx.db().todo()).equals(ctx.db().completed());
            Color pc = UiUtil.priorityColor(t.getPriority());
            String esc = t.getTitle().replace("&", "&amp;").replace("<", "&lt;");
            Chip l = new Chip(esc, pc, UiUtil.tint(pc, 0.86), done);
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            l.setMaximumSize(new Dimension(Integer.MAX_VALUE, l.getPreferredSize().height));
            l.setToolTipText(t.getTitle() + "  [" + t.getPriority() + ", " + t.getStatusOn(date, ctx.db().todo()) + "]  - double-click to open, drag to reschedule");
            UiUtil.makeDraggable(l, () -> UiUtil.Payload.encode(t, date), this);
            UiUtil.onDoubleClick(l, () -> TaskActions.open(ctx, t, date));
            UiUtil.onPopup(l, () -> TaskActions.popup(ctx, CalendarPanel.this, t, date));
            return l;
        }
    }

    private void drop(UiUtil.Payload p, LocalDate to) {
        Task t = ctx.db().findTask(p.taskId());
        if (t == null || p.day().equals(to)) return;
        try {
            boolean occurrenceOnly = true;
            if (t.isRecurring()) {
                Object[] options = {"This occurrence only", "Whole series", "Cancel"};
                int r = JOptionPane.showOptionDialog(this, "\"" + t.getTitle() + "\" repeats. Move only this occurrence, or the whole series?",
                        "Reschedule recurring task", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
                if (r == 2 || r == JOptionPane.CLOSED_OPTION) return;
                occurrenceOnly = r == 0;
            }
            ctx.undo().run(new bankflow.service.RescheduleCommand(ctx.tasks(), t, p.day(), to, occurrenceOnly, ctx.user()));
            ctx.refreshAll();
        } catch (RuntimeException ex) {
            UiUtil.showError(this, ex);
        }
    }
}
