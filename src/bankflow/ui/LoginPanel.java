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
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                g2.setPaint(new GradientPaint(0, 0, Theme.NAVY, w, h, new Color(0x0C6B63)));
                g2.fillRect(0, 0, w, h);
                g2.setColor(new Color(255, 255, 255, 9));
                g2.fillOval(w - 200, -110, 340, 340);
                // rising bars with a growth line and a gold coin along the bottom
                int base = h - 28, x0 = 34;
                int[] bars = {24, 38, 32, 54, 46, 72, 64, 88};
                int bw = (w - 2 * x0 - 7 * 10) / 8;
                java.awt.geom.Path2D.Float line = new java.awt.geom.Path2D.Float();
                for (int i = 0; i < bars.length; i++) {
                    int bx = x0 + i * (bw + 10), by = base - bars[i];
                    g2.setPaint(new GradientPaint(0, by, new Color(255, 255, 255, 62), 0, base, new Color(255, 255, 255, 8)));
                    g2.fillRoundRect(bx, by, bw, bars[i], 8, 8);
                    if (i == 0) line.moveTo(bx + bw / 2f, by - 18); else line.lineTo(bx + bw / 2f, by - 18);
                }
                g2.setColor(new Color(Theme.GOLD.getRed(), Theme.GOLD.getGreen(), Theme.GOLD.getBlue(), 190));
                g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(line);
                int lx = x0 + 7 * (bw + 10) + bw / 2, ly = base - bars[7] - 18;
                g2.setColor(Theme.GOLD);
                g2.fillOval(lx - 9, ly - 9, 18, 18);
                g2.setColor(new Color(255, 255, 255, 150));
                g2.setStroke(new BasicStroke(1.6f));
                g2.drawArc(lx - 5, ly - 5, 10, 10, 40, 200);
                g2.dispose();
            }
        };
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(38, 36, 30, 32));
        p.setPreferredSize(new Dimension(380, 10));

        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        brand.setOpaque(false);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
        brand.add(new JLabel(new ImageIcon(UiUtil.logo(96).getScaledInstance(48, 48, Image.SCALE_SMOOTH))));
        JLabel name = new JLabel("BankFlow");
        name.setFont(Theme.font(Font.BOLD, 26f));
        name.setForeground(Color.WHITE);
        brand.add(name);
        p.add(brand);
        p.add(Box.createVerticalStrut(34));

        JLabel head = new JLabel("<html><body style='width:300px'>Banking work,<br>in flow.</body></html>");
        head.setFont(Theme.font(Font.BOLD, 30f));
        head.setForeground(Color.WHITE);
        head.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(head);
        Font tagFont = Theme.font(Font.PLAIN, 13.5f);
        JLabel tag = new JLabel(wrapHtml("Plan, assign and deliver the daily work of your branch, back office and compliance teams.", tagFont, 296));
        tag.setFont(tagFont);
        tag.setForeground(new Color(0xBBD0D8));
        tag.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(Box.createVerticalStrut(10));
        p.add(tag);
        p.add(Box.createVerticalStrut(26));
        p.add(feature("kanban", "Kanban and calendar", "One board per day, drag to reschedule"));
        p.add(Box.createVerticalStrut(12));
        p.add(feature("calendar", "Automatic roll-over", "Unfinished work moves on, priority goes up"));
        p.add(Box.createVerticalStrut(12));
        p.add(feature("projects", "Full audit trail", "Every change is recorded with who and when"));
        p.add(Box.createVerticalGlue());
        return p;
    }

    /** Breaks a text into lines that fit the width (Swing's HTML labels do not wrap reliably inside a BoxLayout). */
    private static String wrapHtml(String text, Font font, int width) {
        FontMetrics fm = new JLabel().getFontMetrics(font);
        StringBuilder out = new StringBuilder("<html>"), line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.length() == 0 ? word : line + " " + word;
            if (fm.stringWidth(next) > width && line.length() > 0) { out.append(line).append("<br>"); line = new StringBuilder(word); }
            else line = new StringBuilder(next);
        }
        return out.append(line).append("</html>").toString();
    }

    private JComponent feature(String icon, String title, String text) {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        JComponent badge = new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(40, 40); }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(255, 255, 255, 30));
                g2.fillRoundRect(0, 0, 40, 40, 12, 12);
                Widgets.Icons.paint(g2, icon, 11, 10, 18, Color.WHITE);
                g2.dispose();
            }
        };
        row.add(badge, BorderLayout.WEST);
        JPanel t = new JPanel();
        t.setOpaque(false);
        t.setLayout(new BoxLayout(t, BoxLayout.Y_AXIS));
        JLabel a = new JLabel(title);
        a.setFont(Theme.font(Font.BOLD, 13f));
        a.setForeground(Color.WHITE);
        JLabel b = new JLabel(text);
        b.setFont(Theme.font(Font.PLAIN, 11.5f));
        b.setForeground(new Color(0xA9C3CB));
        t.add(a); t.add(b);
        row.add(t, BorderLayout.CENTER);
        return row;
    }

    private JPanel formPanel(Runnable onQuit) {
        JPanel p = new JPanel();
        p.setBackground(Theme.CARD);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(52, 48, 30, 48));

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
        JLabel demo = new JLabel("<html>Demo accounts: <b>admin</b> / admin123 &nbsp;&middot;&nbsp; <b>emily</b> / emily123</html>");
        demo.setFont(Theme.font(Font.PLAIN, 11.5f));
        demo.setForeground(Theme.FAINT);
        demo.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(demo);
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
