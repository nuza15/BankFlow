package bankflow;

import bankflow.data.FileTaskRepository;
import bankflow.model.*;
import bankflow.ui.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Renders the main screens off-screen to PNG files (works without a display). */
public class ScreenshotTool {
    static void layoutAll(Container c) {
        c.doLayout();
        for (Component x : c.getComponents()) if (x instanceof Container cc) layoutAll(cc);
    }

    static void shot(JComponent c, int w, int h, String name) throws Exception {
        c.setSize(w, h);
        layoutAll(c); layoutAll(c);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0, 0, w, h);
        c.printAll(g);
        g.dispose();
        ImageIO.write(img, "png", new java.io.File("/tmp/shots/" + name + ".png"));
    }

    public static void main(String[] a) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Files.createDirectories(Paths.get("/tmp/shots"));
        Path dir = Files.createTempDirectory("bf-shots");
        Theme.install();
        AppContext ctx = new AppContext(new FileTaskRepository(dir.resolve("d.dat")));
        ctx.setUser((TeamMember) ctx.db().findUser("admin"));
        SwingUtilities.invokeAndWait(() -> {
            try {
                FilterBar fb = new FilterBar(ctx);
                JPanel k = wrap(fb, new KanbanPanel(ctx, fb));
                shot(k, 1050, 640, "kanban");
                shot(wrap(fb, new BacklogPanel(ctx, fb)), 1050, 560, "backlog");
                shot(wrap(fb, new CalendarPanel(ctx, fb)), 1050, 640, "calendar");
                java.util.Map<String, AbstractButton> nav = new java.util.LinkedHashMap<>();
                Sidebar sb = new Sidebar(ctx, java.util.List.of("Backlog", "Kanban Board", "Calendar"), java.util.List.of("Projects", "Team", "Types & Statuses"),
                        java.util.Map.of("Backlog", "backlog", "Kanban Board", "kanban", "Calendar", "calendar", "Projects", "projects", "Team", "team", "Types & Statuses", "settings"),
                        nav, n -> { }, () -> { });
                nav.get("Kanban Board").setSelected(true);
                shot(sb, 222, 640, "sidebar");
                shot(new LoginPanel(ctx, u -> { }, () -> { }), 780, 470, "login");
                shot(new ProjectsPanel(ctx), 1050, 300, "projects");
                shot(new TeamPanel(ctx), 1050, 300, "team");
                shot(new SettingsPanel(ctx), 1050, 360, "settings");
                System.out.println("screenshots done");
            } catch (Exception e) { e.printStackTrace(); }
        });
        System.exit(0);
    }

    static JPanel wrap(FilterBar fb, JPanel p) {
        JPanel w = new JPanel(new BorderLayout());
        w.add(fb, BorderLayout.NORTH); w.add(p, BorderLayout.CENTER);
        return w;
    }
}
