package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.Task;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.prefs.Preferences;
import javax.swing.*;

/**
 * Main window: menu bar with keyboard shortcuts, navigation sidebar, shared search and filters,
 * status bar, and a timer that runs the end-of-day rescheduling when midnight passes.
 */
public class MainFrame extends JFrame {
    private static final String BACKLOG = "Backlog", KANBAN = "Kanban Board", CALENDAR = "Calendar",
            PROJECTS = "Projects", TEAM = "Team", SETTINGS = "Types & Statuses";

    private final AppContext ctx;
    private final Runnable onLogout;
    private final CardLayout cards = new CardLayout();
    private final JPanel center = new JPanel(cards);
    private final FilterBar filterBar;
    private final List<Refreshable> panels = new ArrayList<>();
    private final Map<String, AbstractButton> navButtons = new LinkedHashMap<>();
    private final JLabel statusLeft = new JLabel();
    private final JLabel statusRight = new JLabel();
    private String current = KANBAN;
    private LocalDate lastSeenDay = LocalDate.now();
    private final Preferences prefs = Preferences.userNodeForPackage(MainFrame.class);

    public MainFrame(AppContext ctx, Runnable onLogout) {
        super("BankFlow");
        this.ctx = ctx;
        this.onLogout = onLogout;
        ctx.setFrame(this);
        setIconImage(UiUtil.appIcon());

        filterBar = new FilterBar(ctx);
        BacklogPanel backlog = new BacklogPanel(ctx, filterBar);
        KanbanPanel kanban = new KanbanPanel(ctx, filterBar);
        CalendarPanel calendar = new CalendarPanel(ctx, filterBar);
        center.add(backlog, BACKLOG); center.add(kanban, KANBAN); center.add(calendar, CALENDAR);
        panels.add(backlog); panels.add(kanban); panels.add(calendar);
        if (ctx.user().isAdmin()) {
            ProjectsPanel pp = new ProjectsPanel(ctx); TeamPanel tp = new TeamPanel(ctx); SettingsPanel sp = new SettingsPanel(ctx);
            center.add(pp, PROJECTS); center.add(tp, TEAM); center.add(sp, SETTINGS);
            panels.add(pp); panels.add(tp); panels.add(sp);
        }
        filterBar.setOnChange(this::refreshViews);
        ctx.setRefreshAll(this::refreshAll);

        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Theme.BG);
        center.setBackground(Theme.BG);
        main.add(filterBar, BorderLayout.NORTH);
        main.add(center, BorderLayout.CENTER);
        getContentPane().add(buildSidebar(), BorderLayout.WEST);
        getContentPane().add(main, BorderLayout.CENTER);
        getContentPane().add(buildStatusBar(), BorderLayout.SOUTH);
        setJMenuBar(buildMenuBar());

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() { @Override public void windowClosing(WindowEvent e) { exit(); } });
        restoreBounds();
        showCard(KANBAN);
        updateStatusBar("Ready.");

        new Timer(30_000, e -> checkNewDay()).start();
    }

    // ------------------------------------------------------------------ construction
    private JPanel buildSidebar() {
        java.util.Map<String, String> icons = java.util.Map.of(BACKLOG, "backlog", KANBAN, "kanban", CALENDAR, "calendar",
                PROJECTS, "projects", TEAM, "team", SETTINGS, "settings");
        List<String> admin = ctx.user().isAdmin() ? List.of(PROJECTS, TEAM, SETTINGS) : List.of();
        return new Sidebar(ctx, List.of(BACKLOG, KANBAN, CALENDAR), admin, icons, navButtons, this::showCard, this::logout);
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Color.WHITE);
        statusLeft.setForeground(Theme.MUTED); statusRight.setForeground(Theme.MUTED);
        statusLeft.setFont(Theme.font(Font.PLAIN, 12f)); statusRight.setFont(Theme.font(Font.PLAIN, 12f));
        bar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER), BorderFactory.createEmptyBorder(6, 14, 6, 14)));
        bar.add(statusLeft, BorderLayout.WEST);
        bar.add(statusRight, BorderLayout.EAST);
        return bar;
    }

    private JMenuBar buildMenuBar() {
        int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        JMenuBar bar = new JMenuBar();

        JMenu file = new JMenu("File"); file.setMnemonic('F');
        file.add(item("New Task...", KeyStroke.getKeyStroke(KeyEvent.VK_N, mask), () -> TaskActions.open(ctx, null, LocalDate.now())));
        file.addSeparator();
        file.add(item("Log out", null, this::logout));
        file.add(item("Exit", KeyStroke.getKeyStroke(KeyEvent.VK_Q, mask), this::exit));
        bar.add(file);

        JMenu view = new JMenu("View"); view.setMnemonic('V');
        view.add(item(BACKLOG, KeyStroke.getKeyStroke(KeyEvent.VK_1, mask), () -> showCard(BACKLOG)));
        view.add(item(KANBAN, KeyStroke.getKeyStroke(KeyEvent.VK_2, mask), () -> showCard(KANBAN)));
        view.add(item(CALENDAR, KeyStroke.getKeyStroke(KeyEvent.VK_3, mask), () -> showCard(CALENDAR)));
        if (ctx.user().isAdmin()) {
            view.addSeparator();
            view.add(item(PROJECTS, KeyStroke.getKeyStroke(KeyEvent.VK_4, mask), () -> showCard(PROJECTS)));
            view.add(item(TEAM, KeyStroke.getKeyStroke(KeyEvent.VK_5, mask), () -> showCard(TEAM)));
            view.add(item(SETTINGS, KeyStroke.getKeyStroke(KeyEvent.VK_6, mask), () -> showCard(SETTINGS)));
        }
        view.addSeparator();
        view.add(item("Find / Search", KeyStroke.getKeyStroke(KeyEvent.VK_F, mask), () -> { if (filterBar.isVisible()) filterBar.focusSearch(); }));
        view.add(item("Reload data", KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), this::reloadData));
        bar.add(view);

        if (ctx.user().isAdmin()) {
            JMenu tools = new JMenu("Tools"); tools.setMnemonic('T');
            tools.add(item("Run end-of-day rescheduling for today now...", null, this::runEndOfDayNow));
            bar.add(tools);
        }

        JMenu help = new JMenu("Help"); help.setMnemonic('H');
        help.add(item("Keyboard shortcuts", KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0), this::showShortcuts));
        help.add(item("About BankFlow", null, () -> JOptionPane.showMessageDialog(this,
                "BankFlow 1.0\nTask management for banking teams.\nSoftware Engineering semester project 2026-2027.", "About", JOptionPane.INFORMATION_MESSAGE)));
        bar.add(help);
        return bar;
    }

    private JMenuItem item(String text, KeyStroke key, Runnable r) {
        JMenuItem m = new JMenuItem(text);
        if (key != null) m.setAccelerator(key);
        m.addActionListener(e -> r.run());
        return m;
    }

    // ------------------------------------------------------------------ behaviour
    private void showCard(String name) {
        current = name;
        cards.show(center, name);
        AbstractButton b = navButtons.get(name);
        if (b != null) b.setSelected(true);
        filterBar.setVisible(name.equals(BACKLOG) || name.equals(KANBAN) || name.equals(CALENDAR));
        refreshViews();
    }

    public void refreshViews() {
        for (Refreshable r : panels) r.refresh();
        updateStatusBar(null);
    }

    public void refreshAll() {
        filterBar.reload();
        refreshViews();
    }

    private String lastMessage = "";

    private void updateStatusBar(String message) {
        if (message != null) lastMessage = message;
        statusLeft.setText(lastMessage);
        LocalDate last = ctx.db().getLastProcessedDay();
        statusRight.setText(ctx.user().getFullName() + " (" + ctx.user().getRole() + ")   |   Today: " + LocalDate.now().format(UiUtil.DATE)
                + "   |   Tasks: " + ctx.db().getTasks().size() + "   |   Data: " + ctx.repository().describe()
                + (last == null ? "" : "   |   End-of-day processed up to " + last.format(UiUtil.DATE)));
    }

    /** F5: loads changes made by other users from the database. */
    private void reloadData() {
        try {
            if (!ctx.reloadFromStorage()) {
                JOptionPane.showMessageDialog(this, "Your account is no longer active. You will be logged out.", "BankFlow", JOptionPane.WARNING_MESSAGE);
                logout();
                return;
            }
            refreshAll();
            updateStatusBar("Data reloaded from " + ctx.repository().describe() + ".");
        } catch (RuntimeException ex) {
            UiUtil.showError(this, ex);
        }
    }

    private void checkNewDay() {
        LocalDate today = LocalDate.now();
        if (!today.equals(lastSeenDay)) {
            lastSeenDay = today;
            int n;
            try { n = ctx.scheduler().catchUp(today); } catch (RuntimeException ex) { UiUtil.showError(this, ex); return; }
            refreshAll();
            updateStatusBar("A new day started: " + n + " unfinished task(s) were rescheduled to today with a higher priority.");
        }
    }

    private void runEndOfDayNow() {
        int r = JOptionPane.showConfirmDialog(this,
                "This runs the end-of-day rule for TODAY immediately: every unfinished one-time task scheduled today\n"
                        + "moves to tomorrow and its priority rises by one level. Use it to demonstrate the automatic rescheduling.\n\nContinue?",
                "End-of-day rescheduling", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (r != JOptionPane.OK_OPTION) return;
        int n = ctx.scheduler().runEndOfDay(LocalDate.now());
        refreshAll();
        updateStatusBar(n + " task(s) rescheduled to tomorrow with a higher priority.");
    }

    private void showShortcuts() {
        String mod = System.getProperty("os.name").toLowerCase().contains("mac") ? "Cmd" : "Ctrl";
        JOptionPane.showMessageDialog(this,
                mod + "+N  New task\n" + mod + "+1 / 2 / 3  Backlog / Kanban / Calendar\n" + mod + "+4 / 5 / 6  Projects / Team / Types (admin)\n"
                        + mod + "+F  Search     F5  Reload data from the database\n" + mod + "+Left / Right  Previous / next day (Kanban) or period (Calendar)\n"
                        + mod + "+T  Today     Enter / Delete in the Backlog  Edit / delete the selected task\n"
                        + "Drag a card to another column to change its status; drag a task in the Calendar to reschedule it.\n"
                        + "Double-click a task to open it, right-click for more actions. Esc closes dialogs.",
                "Keyboard shortcuts", JOptionPane.INFORMATION_MESSAGE);
    }

    private void restoreBounds() {
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int w = Math.min(prefs.getInt("w", 1240), screen.width), h = Math.min(prefs.getInt("h", 780), screen.height);
        setSize(w, h);
        if (prefs.getInt("x", -1) >= 0) setLocation(prefs.getInt("x", 0), prefs.getInt("y", 0)); else setLocationRelativeTo(null);
        if (prefs.getBoolean("max", false)) setExtendedState(MAXIMIZED_BOTH);
        setMinimumSize(new Dimension(980, 560));
    }

    private void saveBounds() {
        boolean max = (getExtendedState() & MAXIMIZED_BOTH) == MAXIMIZED_BOTH;
        prefs.putBoolean("max", max);
        if (!max) {
            prefs.putInt("x", Math.max(0, getX())); prefs.putInt("y", Math.max(0, getY()));
            prefs.putInt("w", getWidth()); prefs.putInt("h", getHeight());
        }
    }

    private void logout() {
        saveBounds();
        dispose();
        onLogout.run();
    }

    private void exit() {
        saveBounds();
        ctx.repository().flush();
        System.exit(0);
    }
}
