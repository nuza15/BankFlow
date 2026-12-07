package bankflow;

import bankflow.data.FileTaskRepository;
import bankflow.model.*;
import bankflow.ui.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Renders the main screens off-screen to PNG files (works without a display): java -Djava.awt.headless=true ... ScreenshotTool [outDir] */
public class ScreenshotTool {
    static String out = "/tmp/shots";

    static void layoutAll(Container c) {
        c.doLayout();
        for (Component x : c.getComponents()) if (x instanceof Container cc) layoutAll(cc);
    }

    static void shot(JComponent c, int w, int h, String name) throws Exception {
        c.setSize(w, h);
        layoutAll(c); layoutAll(c);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Theme.BG); g.fillRect(0, 0, w, h);
        c.printAll(g);
        paintRenderers(c, c, g);
        g.dispose();
        ImageIO.write(img, "png", new java.io.File(out + "/" + name + ".png"));
    }

    /** Off-screen, Swing does not lay out cell renderers (no peer), so tables and lists are painted cell by cell here. */
    static void paintRenderers(JComponent root, Component c, Graphics2D g) {
        if (c instanceof JTable t && t.isShowing() == false && t.getWidth() > 0) {
            Point o = SwingUtilities.convertPoint(t, 0, 0, root);
            for (int r = 0; r < t.getRowCount(); r++)
                for (int col = 0; col < t.getColumnCount(); col++) {
                    Rectangle rc = t.getCellRect(r, col, false);
                    Component comp = t.prepareRenderer(t.getCellRenderer(r, col), r, col);
                    comp.setBounds(0, 0, rc.width, rc.height);
                    layoutAll((Container) comp);
                    Graphics2D cg = (Graphics2D) g.create(o.x + rc.x, o.y + rc.y, rc.width, rc.height);
                    comp.paint(cg);
                    cg.dispose();
                }
            javax.swing.table.JTableHeader h = t.getTableHeader();
            if (h != null && h.getWidth() > 0) {
                Point ho = SwingUtilities.convertPoint(h, 0, 0, root);
                for (int col = 0; col < t.getColumnCount(); col++) {
                    Rectangle rc = h.getHeaderRect(col);
                    javax.swing.table.TableColumn tc = t.getColumnModel().getColumn(col);
                    Component comp = h.getDefaultRenderer().getTableCellRendererComponent(t, tc.getHeaderValue(), false, false, -1, col);
                    comp.setBounds(0, 0, rc.width, rc.height);
                    Graphics2D cg = (Graphics2D) g.create(ho.x + rc.x, ho.y + rc.y, rc.width, rc.height);
                    comp.paint(cg);
                    cg.dispose();
                }
            }
        }
        if (c instanceof JList<?> l && l.getWidth() > 0) {
            Point o = SwingUtilities.convertPoint(l, 0, 0, root);
            @SuppressWarnings("unchecked") JList<Object> jl = (JList<Object>) l;
            for (int i = 0; i < jl.getModel().getSize(); i++) {
                Rectangle rc = jl.getCellBounds(i, i);
                Component comp = jl.getCellRenderer().getListCellRendererComponent(jl, jl.getModel().getElementAt(i), i, jl.isSelectedIndex(i), false);
                comp.setBounds(0, 0, rc.width, rc.height);
                layoutAll((Container) comp);
                Graphics2D cg = (Graphics2D) g.create(o.x + rc.x, o.y + rc.y, rc.width, rc.height);
                comp.paint(cg);
                cg.dispose();
            }
        }
        if (c instanceof Container k) for (Component x : k.getComponents()) paintRenderers(root, x, g);
    }

    /** A whole window: sidebar + filter bar + screen + status bar. */
    static JPanel window(AppContext ctx, String selected, java.util.function.Function<FilterBar, JPanel> screen, boolean filters) {
        java.util.Map<String, AbstractButton> nav = new java.util.LinkedHashMap<>();
        Sidebar sb = new Sidebar(ctx, List.of("Dashboard", "My Tasks", "Backlog", "Kanban Board", "Calendar"), List.of("Sprint", "Insights"), List.of("Projects", "Team", "Types & Statuses"),
                Map.ofEntries(Map.entry("Sprint", "sprint"), Map.entry("Insights", "insights"), Map.entry("My Tasks", "check"), Map.entry("Dashboard", "dashboard"), Map.entry("Backlog", "backlog"), Map.entry("Kanban Board", "kanban"), Map.entry("Calendar", "calendar"), Map.entry("Projects", "projects"), Map.entry("Team", "team"), Map.entry("Types & Statuses", "settings")),
                nav, n -> { }, () -> { }, () -> { }, () -> { });
        nav.get(selected).setSelected(true);
        FilterBar fb = new FilterBar(ctx);
        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Theme.BG);
        if (filters) main.add(fb, BorderLayout.NORTH);
        main.add(screen.apply(fb), BorderLayout.CENTER);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.add(sb, BorderLayout.WEST);
        root.add(main, BorderLayout.CENTER);
        JLabel st = new JLabel("  Maria Kapanadze (Administrator)   |   Tasks: " + ctx.db().getTasks().size());
        st.setForeground(Theme.MUTED); st.setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8)); st.setOpaque(true); st.setBackground(Theme.CARD);
        root.add(st, BorderLayout.SOUTH);
        return root;
    }

    static void renderAll(AppContext ctx, String suffix) throws Exception {
        shot(window(ctx, "Dashboard", fb -> new DashboardPanel(ctx, n -> { }), false), 1320, 860, "dashboard" + suffix);
        shot(window(ctx, "Kanban Board", fb -> new KanbanPanel(ctx, fb), true), 1320, 780, "kanban" + suffix);
        shot(window(ctx, "Sprint", fb -> new SprintPanel(ctx), false), 1320, 860, "sprint" + suffix);
        shot(window(ctx, "Insights", fb -> new InsightsPanel(ctx), false), 1320, 860, "insights" + suffix);
        TeamMember keep = ctx.user();
        ctx.setUser((TeamMember) ctx.db().findUser("nino"));
        shot(window(ctx, "My Tasks", fb -> new MyTasksPanel(ctx), false), 1320, 700, "mytasks" + suffix);
        ctx.setUser(keep);
        shot(window(ctx, "Backlog", fb -> new BacklogPanel(ctx, fb), true), 1320, 700, "backlog" + suffix);
        shot(window(ctx, "Calendar", fb -> new CalendarPanel(ctx, fb), true), 1320, 780, "calendar" + suffix);
        shot(window(ctx, "Projects", fb -> new ProjectsPanel(ctx), false), 1320, 520, "projects" + suffix);
        shot(window(ctx, "Team", fb -> new TeamPanel(ctx), false), 1320, 520, "team" + suffix);
        shot(new LoginPanel(ctx, u -> { }, () -> { }), 900, 540, "login" + suffix);
        shot(CommandPalettePreview.make(ctx), 700, 420, "palette" + suffix);
        JRootPane rp = new JRootPane();
        rp.setSize(1000, 300);
        rp.getContentPane().setBackground(Theme.BG);
        rp.getContentPane().setLayout(new BorderLayout());
        rp.doLayout();
        Toast.show(rp.getLayeredPane(), "“Verify KYC documents” moved to In Progress", Toast.Kind.SUCCESS);
        shot(rp, 1000, 300, "toast" + suffix);
    }

    public static void main(String[] a) throws Exception {
        System.setProperty("java.awt.headless", "true");
        if (a.length > 0) out = a[0];
        Files.createDirectories(Paths.get(out));
        Path dir = Files.createTempDirectory("bf-shots");
        Charts.ANIMATE = false;
        Theme.install();
        AppContext ctx = new AppContext(new FileTaskRepository(dir.resolve("d.dat")));
        ctx.setUser((TeamMember) ctx.db().findUser("admin"));
        SwingUtilities.invokeAndWait(() -> {
            try {
                Theme.setDark(false); renderAll(ctx, "");
                Theme.setDark(true); renderAll(ctx, "_dark");
                Theme.setDark(false);
                System.out.println("screenshots done");
            } catch (Exception e) { e.printStackTrace(); }
        });
        System.exit(0);
    }
}
