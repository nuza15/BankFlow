package bankflow.ui;

import bankflow.AppContext;
import java.awt.*;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.*;

/** Dark navigation sidebar: brand, workspace and administration links, current user, log out. */
public class Sidebar extends JPanel {
    public Sidebar(AppContext ctx, List<String> workspace, List<String> admin, Map<String, String> icons,
                   Map<String, AbstractButton> navButtons, Consumer<String> onNav, Runnable onLogout) {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(20, 14, 16, 14));
        setPreferredSize(new Dimension(222, 10));

        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brand.setOpaque(false);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        JLabel logo = new JLabel(new ImageIcon(UiUtil.appIcon().getScaledInstance(36, 36, Image.SCALE_SMOOTH)));
        JPanel names = new JPanel();
        names.setOpaque(false);
        names.setLayout(new BoxLayout(names, BoxLayout.Y_AXIS));
        JLabel name = new JLabel("BankFlow");
        name.setForeground(Color.WHITE);
        name.setFont(Theme.font(Font.BOLD, 18f));
        JLabel tag = new JLabel("Task management");
        tag.setForeground(new Color(0x8FA0B8));
        tag.setFont(Theme.font(Font.PLAIN, 11f));
        names.add(name); names.add(tag);
        brand.add(logo); brand.add(names);
        add(brand);
        add(Box.createVerticalStrut(26));

        ButtonGroup g = new ButtonGroup();
        add(sectionLabel("WORKSPACE"));
        for (String n : workspace) addNav(g, n, icons.get(n), navButtons, onNav);
        if (!admin.isEmpty()) {
            add(Box.createVerticalStrut(18));
            add(sectionLabel("ADMINISTRATION"));
            for (String n : admin) addNav(g, n, icons.get(n), navButtons, onNav);
        }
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
        Widgets.AppButton out = new Widgets.AppButton("Log out").kind(Widgets.Kind.SIDEBAR);
        out.setAlignmentX(Component.LEFT_ALIGNMENT);
        out.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        out.addActionListener(e -> onLogout.run());
        add(out);
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setPaint(new GradientPaint(0, 0, Theme.NAVY, 0, getHeight(), Theme.NAVY_DARK));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
    }

    private JLabel sectionLabel(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(new Color(0x7385A0));
        l.setFont(Theme.font(Font.BOLD, 10.5f));
        l.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private void addNav(ButtonGroup g, String name, String icon, Map<String, AbstractButton> navButtons, Consumer<String> onNav) {
        Widgets.NavButton b = new Widgets.NavButton(name, icon);
        b.addActionListener(e -> onNav.accept(name));
        g.add(b);
        navButtons.put(name, b);
        add(b);
        add(Box.createVerticalStrut(4));
    }
}
