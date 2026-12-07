package bankflow.ui;

import bankflow.AppContext;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.*;

/** Dark navigation sidebar: brand, quick-search pill, workspace and administration links, theme switch, current user. */
public class Sidebar extends JPanel {
    private JPanel nav;   // the navigation block; it scrolls when the window is short

    public Sidebar(AppContext ctx, List<String> workspace, List<String> admin, Map<String, String> icons,
                   Map<String, AbstractButton> navButtons, Consumer<String> onNav, Runnable onLogout,
                   Runnable onPalette, Runnable onTheme) {
        this(ctx, workspace, List.of(), admin, icons, navButtons, onNav, onLogout, onPalette, onTheme);
    }

    public Sidebar(AppContext ctx, List<String> workspace, List<String> reports, List<String> admin, Map<String, String> icons,
                   Map<String, AbstractButton> navButtons, Consumer<String> onNav, Runnable onLogout,
                   Runnable onPalette, Runnable onTheme) {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(20, 14, 16, 14));
        setPreferredSize(new Dimension(230, 10));

        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brand.setOpaque(false);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        JLabel logo = new JLabel(new ImageIcon(UiUtil.logo(72).getScaledInstance(38, 38, Image.SCALE_SMOOTH)));
        JPanel names = new JPanel();
        names.setOpaque(false);
        names.setLayout(new BoxLayout(names, BoxLayout.Y_AXIS));
        JLabel name = new JLabel("BankFlow");
        name.setForeground(Color.WHITE);
        name.setFont(Theme.font(Font.BOLD, 18f));
        JLabel tag = new JLabel("Banking task desk");
        tag.setForeground(new Color(0x8FA0B8));
        tag.setFont(Theme.font(Font.PLAIN, 11f));
        names.add(name); names.add(tag);
        brand.add(logo); brand.add(names);
        add(brand);
        add(Box.createVerticalStrut(18));
        add(searchPill(onPalette));
        add(Box.createVerticalStrut(22));

        ButtonGroup g = new ButtonGroup();
        nav = new JPanel();
        nav.setOpaque(false);
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        nav.add(sectionLabel("WORKSPACE"));
        for (String n : workspace) addNav(g, n, icons.get(n), navButtons, onNav);
        if (!reports.isEmpty()) {
            nav.add(Box.createVerticalStrut(14));
            nav.add(sectionLabel("ANALYTICS"));
            for (String n : reports) addNav(g, n, icons.get(n), navButtons, onNav);
        }
        if (!admin.isEmpty()) {
            nav.add(Box.createVerticalStrut(14));
            nav.add(sectionLabel("ADMINISTRATION"));
            for (String n : admin) addNav(g, n, icons.get(n), navButtons, onNav);
        }
        JScrollPane scroll = new JScrollPane(nav, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setViewportBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(0, 0));   // no visible bar; the mouse wheel still scrolls
        scroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        scroll.setMinimumSize(new Dimension(0, 120));   // lets the navigation shrink (and scroll) in a short window instead of overlapping the user block
        add(scroll);
        add(Box.createVerticalGlue());

        JPanel user = new JPanel(new BorderLayout(10, 0));
        user.setOpaque(false);
        user.setAlignmentX(Component.LEFT_ALIGNMENT);
        user.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        user.add(new Widgets.AvatarIcon(ctx.user(), 34), BorderLayout.WEST);
        JPanel who = new JPanel();
        who.setOpaque(false);
        who.setLayout(new BoxLayout(who, BoxLayout.Y_AXIS));
        JLabel un = new JLabel(ctx.user().getFullName());
        un.setForeground(Color.WHITE);
        un.setFont(Theme.font(Font.BOLD, 12.5f));
        JLabel role = new JLabel(ctx.user().getRole());
        role.setForeground(new Color(0x8FA0B8));
        role.setFont(Theme.font(Font.PLAIN, 11f));
        who.add(un); who.add(role);
        user.add(who, BorderLayout.CENTER);
        add(user);
        add(Box.createVerticalStrut(10));

        JPanel foot = new JPanel(new GridLayout(1, 2, 6, 0));
        foot.setOpaque(false);
        foot.setAlignmentX(Component.LEFT_ALIGNMENT);
        foot.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        foot.add(themeButton(onTheme));
        Widgets.AppButton out = new Widgets.AppButton("Log out").kind(Widgets.Kind.SIDEBAR);
        out.addActionListener(e -> onLogout.run());
        foot.add(out);
        add(foot);
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setPaint(new GradientPaint(0, 0, Theme.NAVY, 0, getHeight(), Theme.NAVY_DARK));
        g2.fillRect(0, 0, getWidth(), getHeight());
        // soft teal glow in the lower corner
        g2.setPaint(new RadialGradientPaint(new Point(0, getHeight()), 260f, new float[]{0f, 1f},
                new Color[]{new Color(Theme.ACCENT2.getRed(), Theme.ACCENT2.getGreen(), Theme.ACCENT2.getBlue(), 55), new Color(0, 0, 0, 0)}));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
    }

    private JComponent searchPill(Runnable onPalette) {
        JComponent pill = new JComponent() {
            boolean hover;
            { addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                @Override public void mouseClicked(MouseEvent e) { onPalette.run(); }
            }); setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(new Color(255, 255, 255, hover ? 30 : 18));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.setColor(new Color(255, 255, 255, 28));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                Widgets.Icons.paint(g2, "search", 12, 11, 16, new Color(0xA9B7CC));
                g2.setColor(new Color(0xA9B7CC));
                g2.setFont(Theme.font(Font.PLAIN, 12.5f));
                g2.drawString("Search or jump to...", 36, getHeight() / 2 + 5);
                String k = (System.getProperty("os.name").toLowerCase().contains("mac") ? "⌘" : "Ctrl") + " K";
                g2.setFont(Theme.font(Font.BOLD, 10.5f));
                FontMetrics fm = g2.getFontMetrics();
                int kw = fm.stringWidth(k) + 12;
                g2.setColor(new Color(255, 255, 255, 30));
                g2.fillRoundRect(getWidth() - kw - 8, getHeight() / 2 - 10, kw, 20, 8, 8);
                g2.setColor(new Color(0xC9D4E4));
                g2.drawString(k, getWidth() - kw - 2, getHeight() / 2 + 4);
                g2.dispose();
            }
        };
        pill.setAlignmentX(Component.LEFT_ALIGNMENT);
        pill.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        pill.setPreferredSize(new Dimension(190, 40));
        pill.setToolTipText("Command palette");
        return pill;
    }

    private JComponent themeButton(Runnable onTheme) {
        JComponent b = new JComponent() {
            boolean hover;
            { addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                @Override public void mouseClicked(MouseEvent e) { onTheme.run(); }
            }); setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                if (hover) { g2.setColor(new Color(255, 255, 255, 25)); g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10); }
                Color c = new Color(0xC5D0E0);
                Widgets.Icons.paint(g2, Theme.isDark() ? "sun" : "moon", 8, (getHeight() - 18) / 2, 18, c);
                g2.setColor(c);
                g2.setFont(Theme.font(Font.BOLD, 12.5f));
                g2.drawString(Theme.isDark() ? "Light" : "Dark", 32, getHeight() / 2 + 5);
                g2.dispose();
            }
        };
        b.setToolTipText(Theme.isDark() ? "Switch to the light theme" : "Switch to the dark theme");
        return b;
    }

    private JLabel sectionLabel(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(new Color(0x7385A0));
        l.setFont(Theme.font(Font.BOLD, 10.5f));
        l.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        l.setMaximumSize(new Dimension(Integer.MAX_VALUE, l.getPreferredSize().height));
        return l;
    }

    private void addNav(ButtonGroup g, String name, String icon, Map<String, AbstractButton> navButtons, Consumer<String> onNav) {
        Widgets.NavButton b = new Widgets.NavButton(name, icon);
        b.addActionListener(e -> onNav.accept(name));
        g.add(b);
        navButtons.put(name, b);
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        nav.add(b);
        nav.add(Box.createVerticalStrut(2));
    }
}
