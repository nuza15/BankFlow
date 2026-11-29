package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.TeamMember;
import bankflow.model.User;
import java.awt.*;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Content of the login window: brand panel on the left, form on the right. */
public class LoginPanel extends JPanel {
    private final AppContext ctx;
    private final Consumer<TeamMember> onSuccess;
    private final JTextField username = new JTextField(20);
    private final JPasswordField password = new JPasswordField(20);
    private final JLabel message = new JLabel(" ");
    private final Widgets.AppButton login = new Widgets.AppButton("Log in").primary();

    public LoginPanel(AppContext ctx, Consumer<TeamMember> onSuccess, Runnable onQuit) {
        super(new BorderLayout());
        this.ctx = ctx;
        this.onSuccess = onSuccess;
        add(brandPanel(), BorderLayout.WEST);
        add(formPanel(onQuit), BorderLayout.CENTER);
    }

    public JButton getDefaultButton() { return login; }

    private JPanel brandPanel() {
        JPanel p = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setPaint(new GradientPaint(0, 0, new Color(0x1E3A66), getWidth(), getHeight(), Theme.NAVY_DARK));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(255, 255, 255, 10));
                g2.fillOval(-80, getHeight() - 200, 300, 300);
                g2.fillOval(getWidth() - 120, -90, 220, 220);
                g2.dispose();
            }
        };
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(40, 36, 30, 30));
        p.setPreferredSize(new Dimension(330, 10));

        JLabel logo = new JLabel(new ImageIcon(UiUtil.appIcon().getScaledInstance(56, 56, Image.SCALE_SMOOTH)));
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(logo);
        p.add(Box.createVerticalStrut(18));
        JLabel name = new JLabel("BankFlow");
        name.setFont(Theme.font(Font.BOLD, 30f));
        name.setForeground(Color.WHITE);
        name.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(name);
        JLabel tag = new JLabel("<html><div style='width:215px'>Plan, assign and deliver the daily work of your banking team.</div></html>");
        tag.setFont(Theme.font(Font.PLAIN, 14f));
        tag.setForeground(new Color(0xB8C6DB));
        tag.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(Box.createVerticalStrut(8));
        p.add(tag);
        p.add(Box.createVerticalStrut(34));
        for (String f : new String[]{"Kanban board and calendar for every team", "Overdue work is rescheduled automatically", "Every change is recorded for audit"}) {
            JLabel l = new JLabel("<html><div style='width:215px'><font color='#F2B544'>\u25CF</font>&nbsp;&nbsp;" + f + "</div></html>");
            l.setFont(Theme.font(Font.PLAIN, 13f));
            l.setForeground(Color.WHITE);
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            l.setBorder(new EmptyBorder(0, 0, 12, 0));
            p.add(l);
        }
        p.add(Box.createVerticalGlue());
        JLabel foot = new JLabel("Software Engineering semester project");
        foot.setForeground(new Color(0x7F91AB));
        foot.setFont(Theme.font(Font.PLAIN, 11f));
        foot.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(foot);
        return p;
    }

    private JPanel formPanel(Runnable onQuit) {
        JPanel p = new JPanel();
        p.setBackground(Color.WHITE);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(44, 44, 30, 44));

        JLabel h = new JLabel("Welcome back");
        h.setFont(Theme.font(Font.BOLD, 24f));
        h.setForeground(Theme.TEXT);
        h.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel sub = new JLabel("Log in to continue to your workspace");
        sub.setForeground(Theme.MUTED);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(h); p.add(Box.createVerticalStrut(4)); p.add(sub); p.add(Box.createVerticalStrut(26));

        Widgets.style(username); Widgets.style(password);
        p.add(label("Username")); p.add(field(username)); p.add(Box.createVerticalStrut(12));
        p.add(label("Password")); p.add(field(password));
        message.setForeground(Theme.DANGER);
        message.setFont(Theme.font(Font.PLAIN, 12f));
        message.setAlignmentX(Component.LEFT_ALIGNMENT);
        message.setBorder(new EmptyBorder(8, 0, 8, 0));
        p.add(message);

        login.setAlignmentX(Component.LEFT_ALIGNMENT);
        login.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        login.addActionListener(e -> tryLogin());
        p.add(login);
        p.add(Box.createVerticalStrut(14));

        JPanel links = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        links.setOpaque(false);
        links.setAlignmentX(Component.LEFT_ALIGNMENT);
        links.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        Widgets.AppButton register = new Widgets.AppButton("Request an account").ghost();
        Widgets.AppButton quit = new Widgets.AppButton("Quit").ghost();
        register.addActionListener(e -> register());
        quit.addActionListener(e -> onQuit.run());
        links.add(register); links.add(quit);
        p.add(links);
        p.add(Box.createVerticalGlue());
        return p;
    }

    private JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(Font.BOLD, 12f));
        l.setForeground(Theme.TEXT);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        l.setBorder(new EmptyBorder(0, 0, 4, 0));
        return l;
    }

    private JComponent field(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setPreferredSize(new Dimension(300, 38));
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        return c;
    }

    private void tryLogin() {
        User u = ctx.auth().login(username.getText(), new String(password.getPassword()));
        if (u instanceof TeamMember m) { onSuccess.accept(m); return; }
        User known = ctx.db().findUser(username.getText().trim());
        message.setText(known != null && !known.isActive() && known.authenticateIgnoringState(new String(password.getPassword()))
                ? "Your account is waiting for administrator approval." : "Wrong username or password.");
        password.setText("");
        password.requestFocusInWindow();
    }

    private void register() {
        JTextField name = new JTextField(20), user = new JTextField(20), mail = new JTextField(20);
        JPasswordField pw = new JPasswordField(20);
        Widgets.style(name); Widgets.style(user); Widgets.style(mail); Widgets.style(pw);
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 4));
        p.add(new JLabel("Full name *")); p.add(name); p.add(new JLabel("Username *")); p.add(user);
        p.add(new JLabel("Email")); p.add(mail); p.add(new JLabel("Password * (min. 6 characters)")); p.add(pw);
        if (JOptionPane.showConfirmDialog(this, p, "Request an account", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
            ctx.auth().register(name.getText(), user.getText(), mail.getText(), new String(pw.getPassword()));
            JOptionPane.showMessageDialog(this, "Your request was sent. You can log in after an administrator approves it.", "BankFlow", JOptionPane.INFORMATION_MESSAGE);
        } catch (RuntimeException ex) { UiUtil.showError(this, ex); }
    }
}
