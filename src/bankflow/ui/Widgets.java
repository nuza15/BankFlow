package bankflow.ui;

import bankflow.model.Priority;
import bankflow.model.User;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.text.JTextComponent;

/** Custom-painted components that give BankFlow its look (plain Swing, no libraries). */
public final class Widgets {
    private Widgets() { }

    private static Graphics2D aa(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    // ------------------------------------------------------------------ buttons
    public enum Kind { PRIMARY, SECONDARY, GHOST, DANGER, SIDEBAR }

    public static class AppButton extends JButton {
        private Kind kind = Kind.SECONDARY;
        private boolean hover;

        public AppButton(String text) {
            super(text);
            setContentAreaFilled(false); setFocusPainted(false); setBorderPainted(false); setOpaque(false);
            setFont(Theme.font(Font.BOLD, 12.5f));
            setBorder(new EmptyBorder(8, 16, 8, 16));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        public AppButton kind(Kind k) { this.kind = k; repaint(); return this; }
        public AppButton primary() { return kind(Kind.PRIMARY); }
        public AppButton ghost() { return kind(Kind.GHOST); }
        public AppButton danger() { return kind(Kind.DANGER); }

        @Override public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width, Math.max(d.height, 34));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            boolean on = isEnabled(), down = getModel().isPressed();
            Color bg = null, line = null, fg = Theme.TEXT;
            boolean gradient = false;
            switch (kind) {
                case PRIMARY -> { bg = down ? Theme.ACCENT_DARK : hover ? Theme.ACCENT2 : Theme.ACCENT; fg = Theme.ON_ACCENT; gradient = on; }
                case GHOST -> { bg = hover ? Theme.ACCENT_SOFT : null; fg = Theme.ACCENT; }
                case DANGER -> { bg = hover ? UiUtil.tint(Theme.DANGER, 0.85) : Theme.CARD; line = UiUtil.tint(Theme.DANGER, 0.55); fg = Theme.DANGER; }
                case SIDEBAR -> { bg = hover ? new Color(255, 255, 255, 25) : null; fg = new Color(0xC5D0E0); }
                default -> { bg = down ? Theme.BORDER : hover ? Theme.HOVER : Theme.CARD; line = Theme.BORDER; }
            }
            if (!on) { fg = Theme.MUTED; if (kind == Kind.PRIMARY) bg = Theme.FIELD; }
            if (gradient) {
                Color top = hover ? Theme.ACCENT2 : Theme.ACCENT2, bottom = down ? Theme.ACCENT_DARK : Theme.ACCENT;
                if (Theme.isDark()) { top = hover ? Theme.ACCENT_DARK : Theme.ACCENT; bottom = down ? Theme.ACCENT2 : Theme.ACCENT2; }
                g2.setPaint(new GradientPaint(0, 0, top, 0, getHeight(), bottom));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            } else if (bg != null) { g2.setColor(bg); g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10); }
            if (line != null) { g2.setColor(line); g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10); }
            g2.dispose();
            setForeground(fg);
            super.paintComponent(g);
        }
    }

    /** Segmented-control style toggle (used for Day / Week / Month and "My tasks"). */
    public static class AppToggle extends JToggleButton {
        private boolean hover;

        public AppToggle(String text, boolean selected) {
            super(text, selected);
            setContentAreaFilled(false); setFocusPainted(false); setBorderPainted(false); setOpaque(false);
            setFont(Theme.font(Font.BOLD, 12.5f));
            setBorder(new EmptyBorder(8, 14, 8, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        @Override public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width, Math.max(d.height, 34));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            boolean sel = isSelected();
            g2.setColor(sel ? Theme.ACCENT : hover ? Theme.HOVER : Theme.CARD);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.setColor(sel ? Theme.ACCENT : Theme.BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.dispose();
            setForeground(sel ? Theme.ON_ACCENT : Theme.TEXT);
            super.paintComponent(g);
        }
    }

    // ------------------------------------------------------------------ pills, avatars
    public static class Pill extends JLabel {
        private final Color bg;

        public Pill(String text, Color fg, Color bg) {
            super(text);
            this.bg = bg;
            setForeground(fg);
            setFont(Theme.font(Font.BOLD, 11f));
            setBorder(new EmptyBorder(2, 9, 2, 9));
            setOpaque(false);
        }

        public static Pill priority(Priority p) {
            Color c = UiUtil.priorityColor(p);
            return new Pill(p.toString(), UiUtil.pillText(c), UiUtil.tint(c, 0.85));
        }

        public static Pill colored(String text, Color c) { return new Pill(text, UiUtil.pillText(c), UiUtil.tint(c, 0.85)); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final Color[] AVATARS = {new Color(0x3B82F6), new Color(0x8B5CF6), new Color(0x14A38B), new Color(0xE0792B), new Color(0xD6457A), new Color(0x5B7189)};

    public static Color avatarColor(User u) { return AVATARS[Math.abs(u.getId()) % AVATARS.length]; }

    public static void paintAvatar(Graphics2D g2, User u, int x, int y, int d) {
        g2.setColor(Theme.CARD);
        g2.fillOval(x - 2, y - 2, d + 4, d + 4);
        Color ac = avatarColor(u);
        g2.setPaint(new GradientPaint(x, y, ac.brighter(), x + d, y + d, ac.darker()));
        g2.fillOval(x, y, d, d);
        g2.setColor(Color.WHITE);
        g2.setFont(Theme.font(Font.BOLD, d * 0.38f));
        FontMetrics fm = g2.getFontMetrics();
        String s = u.getInitials();
        g2.drawString(s, x + (d - fm.stringWidth(s)) / 2, y + (d + fm.getAscent() - fm.getDescent()) / 2);
    }

    /** Overlapping circles with the initials of the assigned people. */
    public static class AvatarStack extends JComponent {
        private final List<? extends User> users;
        private final int d;

        public AvatarStack(List<? extends User> users, int d) {
            this.users = users; this.d = d;
            setOpaque(false);
            if (!users.isEmpty()) setToolTipText(String.join(", ", users.stream().map(User::getFullName).toList()));
        }

        @Override public Dimension getPreferredSize() {
            int n = Math.min(users.size(), 3) + (users.size() > 3 ? 1 : 0);
            return new Dimension(n == 0 ? 0 : (n - 1) * (d - 7) + d + 4, d + 4);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            int x = 2;
            for (int i = 0; i < Math.min(users.size(), 3); i++) { paintAvatar(g2, users.get(i), x, 2, d); x += d - 7; }
            if (users.size() > 3) {
                g2.setColor(Theme.CARD); g2.fillOval(x - 2, 0, d + 4, d + 4);
                g2.setColor(Theme.FIELD); g2.fillOval(x, 2, d, d);
                g2.setColor(Theme.TEXT); g2.setFont(Theme.font(Font.BOLD, d * 0.36f));
                String s = "+" + (users.size() - 3); FontMetrics fm = g2.getFontMetrics();
                g2.drawString(s, x + (d - fm.stringWidth(s)) / 2, 2 + (d + fm.getAscent() - fm.getDescent()) / 2);
            }
            g2.dispose();
        }
    }

    public static class AvatarIcon extends JComponent {
        private final User user; private final int d;
        public AvatarIcon(User user, int d) { this.user = user; this.d = d; setOpaque(false); }
        @Override public Dimension getPreferredSize() { return new Dimension(d + 4, d + 4); }
        @Override protected void paintComponent(Graphics g) { Graphics2D g2 = aa(g); paintAvatar(g2, user, 2, 2, d); g2.dispose(); }
    }

    // ------------------------------------------------------------------ panels
    /** Rounded panel with an optional soft shadow and optional coloured accent bar on the left. */
    public static class RoundedPanel extends JPanel {
        private Color fill = null;
        private Color line = Theme.BORDER;
        private Color accent, topAccent;
        private boolean hover, hoverable;
        private int arc = 14;
        private boolean shadow = true;

        public RoundedPanel(LayoutManager lm) { super(lm); setOpaque(false); }

        public RoundedPanel fill(Color c) { fill = c; return this; }
        public RoundedPanel line(Color c) { line = c; return this; }
        public RoundedPanel accent(Color c) { accent = c; return this; }
        public RoundedPanel arc(int a) { arc = a; return this; }
        /** A 3 px coloured strip along the top edge (used for Kanban columns). */
        public RoundedPanel topAccent(Color c) { topAccent = c; return this; }
        /** Border and shadow react to the mouse (used for task cards). */
        public RoundedPanel hoverable() {
            if (hoverable) return this;
            hoverable = true;
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
            return this;
        }
        public RoundedPanel shadow(boolean s) { shadow = s; return this; }
        /** Sets padding; the bottom gets 4 extra pixels that are used by the shadow. */
        public RoundedPanel pad(int t, int l, int b, int r) { setBorder(new EmptyBorder(t, l, b + (shadow ? 4 : 0), r)); return this; }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            int w = getWidth() - 1, h = getHeight() - 1 - (shadow ? 4 : 0);
            if (shadow) {
                for (int i = 3; i >= 1; i--) {
                    g2.setColor(Theme.isDark() ? new Color(0, 0, 0, hover ? 70 : 38) : new Color(16, 28, 56, hover ? 20 : 9));
                    g2.fillRoundRect(1 - (i - 1) / 2, i, w - 1 + (i - 1), h, arc + 2, arc + 2);
                }
            }
            g2.setColor(fill != null ? fill : Theme.CARD);
            g2.fillRoundRect(0, 0, w, h, arc, arc);
            if (accent != null) {
                Shape old = g2.getClip();
                g2.setClip(new java.awt.geom.RoundRectangle2D.Float(0, 0, w, h, arc, arc));
                g2.setColor(accent);
                g2.fillRect(0, 0, 4, h + 1);
                g2.setClip(old);
            }
            if (topAccent != null) {
                Shape old = g2.getClip();
                g2.setClip(new java.awt.geom.RoundRectangle2D.Float(0, 0, w, h, arc, arc));
                g2.setColor(topAccent);
                g2.fillRect(0, 0, w + 1, 3);
                g2.setClip(old);
            }
            if (line != null) { g2.setColor(hover ? UiUtil.tint(Theme.ACCENT, 0.2) : line); g2.drawRoundRect(0, 0, w, h, arc, arc); }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static class RoundBorder implements Border {
        private final Color color; private final int arc;
        public RoundBorder(Color color, int arc) { this.color = color; this.arc = arc; }
        public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = aa(g);
            g2.setColor(c.hasFocus() || (c instanceof JTextComponent t && t.hasFocus()) ? Theme.ACCENT : color);
            g2.drawRoundRect(x, y, w - 1, h - 1, arc, arc);
            g2.dispose();
        }
        public Insets getBorderInsets(Component c) { return new Insets(6, 10, 6, 10); }
        public boolean isBorderOpaque() { return false; }
    }

    /** Text field with a rounded border and a grey hint text while empty. */
    public static class SearchField extends JTextField {
        private final String hint;
        public SearchField(int columns, String hint) {
            super(columns);
            this.hint = hint;
            setBorder(new RoundBorder(Theme.FIELD, 10));
            setBackground(Theme.CARD);
            setForeground(Theme.TEXT);
            setCaretColor(Theme.TEXT);
        }
        @Override public Dimension getPreferredSize() { Dimension d = super.getPreferredSize(); return new Dimension(d.width, Math.max(d.height, 34)); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            g2.setColor(getBackground());
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.dispose();
            super.paintComponent(g);
            if (getText().isEmpty() && hint != null && !hasFocus()) {
                Graphics2D h = aa(g);
                h.setColor(Theme.FAINT);
                h.setFont(getFont());
                FontMetrics fm = h.getFontMetrics();
                h.drawString(hint, getInsets().left, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                h.dispose();
            }
        }
    }

    /** Gives plain Swing inputs the rounded look. */
    public static void style(JTextComponent c) {
        c.setBorder(new RoundBorder(Theme.FIELD, 10));
        c.setBackground(Theme.CARD);
        c.setForeground(Theme.TEXT);
        c.setCaretColor(Theme.TEXT);
    }

    /** Page header: big title, grey subtitle, actions on the right. */
    public static JPanel header(String title, String subtitle, JComponent east) {
        JPanel p = new JPanel(new BorderLayout(12, 0));
        p.setOpaque(false);
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(title);
        t.setFont(Theme.font(Font.BOLD, 22f));
        t.setForeground(Theme.TEXT);
        left.add(t);
        if (subtitle != null) {
            JLabel s = new JLabel(subtitle);
            s.setFont(Theme.font(Font.PLAIN, 12.5f));
            s.setForeground(Theme.MUTED);
            left.add(s);
        }
        p.add(left, BorderLayout.WEST);
        if (east != null) p.add(east, BorderLayout.EAST);
        p.setBorder(new EmptyBorder(0, 0, 12, 0));
        return p;
    }

    /** Card that wraps a table with a scroll pane. */
    public static RoundedPanel tableCard(JTable table) {
        RoundedPanel card = new RoundedPanel(new BorderLayout()).pad(1, 1, 1, 1);
        JScrollPane sp = new JScrollPane(table);
        thinScroll(sp);
        sp.getViewport().setBackground(Theme.CARD);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    public static JPanel buttonRow(Component... buttons) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        p.setOpaque(false);
        for (Component b : buttons) p.add(b);
        return p;
    }

    /** Small green "Done" button used on task cards and in My Tasks. */
    public static class DoneButton extends JButton {
        private boolean hover;
        public DoneButton() {
            super("Done");
            setContentAreaFilled(false); setFocusPainted(false); setBorderPainted(false); setOpaque(false);
            setFont(Theme.font(Font.BOLD, 11.5f));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Mark this task as done");
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }
        @Override public Dimension getPreferredSize() {
            return new Dimension(getFontMetrics(getFont()).stringWidth("Done") + 40, 26);
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            Color green = new Color(0x22A06B);
            int w = getWidth(), h = getHeight();
            g2.setColor(hover ? green : UiUtil.tint(green, 0.86));
            g2.fillRoundRect(0, 0, w - 1, h - 1, h, h);
            Color fg = hover ? Color.WHITE : UiUtil.pillText(green);
            g2.setColor(fg);
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(11, h / 2, 14, h / 2 + 3);
            g2.drawLine(14, h / 2 + 3, 19, h / 2 - 3);
            g2.setFont(getFont());
            g2.drawString("Done", 25, (h + g2.getFontMetrics().getAscent() - g2.getFontMetrics().getDescent()) / 2);
            g2.dispose();
        }
    }

    /** Rounded square with an icon inside, tinted in the given colour. */
    public static JComponent iconBadge(String icon, Color color, int size) {
        return new JComponent() {
            { setOpaque(false); }
            @Override public Dimension getPreferredSize() { return new Dimension(size, size); }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = aa(g);
                g2.setColor(UiUtil.tint(color, 0.82));
                g2.fillRoundRect(0, 0, size, size, size / 3, size / 3);
                Icons.paint(g2, icon, (size - 18) / 2 + 1, (size - 18) / 2, 18, color);
                g2.dispose();
            }
        };
    }

    /** Small filled dot used in column headers. */
    public static class Dot extends JComponent {
        private final Color color;
        public Dot(Color c) { this.color = c; setOpaque(false); }
        @Override public Dimension getPreferredSize() { return new Dimension(12, 12); }
        @Override protected void paintComponent(Graphics g) { Graphics2D g2 = aa(g); g2.setColor(color); g2.fillOval(1, 1, 10, 10); g2.dispose(); }
    }

    /** Tiny progress bar for subtasks. */
    public static class MiniBar extends JComponent {
        private final int done, total;
        public MiniBar(int done, int total) { this.done = done; this.total = total; setOpaque(false); }
        @Override public Dimension getPreferredSize() { return new Dimension(46, 8); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            g2.setColor(Theme.BORDER); g2.fillRoundRect(0, 2, getWidth(), 5, 5, 5);
            if (total > 0) { g2.setColor(new Color(0x22A06B)); g2.fillRoundRect(0, 2, Math.max(5, getWidth() * done / total), 5, 5, 5); }
            g2.dispose();
        }
    }


    // ------------------------------------------------------------------ scroll bars and combo boxes
    private static class ThinBarUI extends javax.swing.plaf.basic.BasicScrollBarUI {
        @Override protected JButton createDecreaseButton(int o) { return zero(); }
        @Override protected JButton createIncreaseButton(int o) { return zero(); }
        private JButton zero() { JButton b = new JButton(); b.setPreferredSize(new Dimension(0, 0)); b.setMinimumSize(new Dimension(0, 0)); b.setMaximumSize(new Dimension(0, 0)); return b; }
        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) { }
        @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = aa(g);
            g2.setColor(isThumbRollover() ? Theme.FAINT : Theme.FIELD);
            boolean vertical = scrollbar.getOrientation() == Adjustable.VERTICAL;
            if (vertical) g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8);
            else g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8);
            g2.dispose();
        }
    }

    /** Flat scroll pane with slim rounded scroll bars (no frame). */
    public static void thinScroll(JScrollPane sp) {
        sp.setUI(new javax.swing.plaf.basic.BasicScrollPaneUI());
        sp.setBorder(null);
        sp.setViewportBorder(null);
        for (JScrollBar bar : new JScrollBar[]{sp.getVerticalScrollBar(), sp.getHorizontalScrollBar()}) {
            bar.setUI(new ThinBarUI());
            bar.setOpaque(false);
            bar.setPreferredSize(bar.getOrientation() == Adjustable.VERTICAL ? new Dimension(10, 0) : new Dimension(0, 10));
        }
        sp.getVerticalScrollBar().setUnitIncrement(16);
    }

    private static class FlatComboUI extends javax.swing.plaf.basic.BasicComboBoxUI {
        @Override protected JButton createArrowButton() {
            JButton b = new JButton() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = aa(g);
                    g2.setColor(Theme.MUTED);
                    g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    int cx = getWidth() / 2, cy = getHeight() / 2;
                    g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                    g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
                    g2.dispose();
                }
            };
            b.setBorder(null); b.setContentAreaFilled(false); b.setFocusPainted(false); b.setOpaque(false);
            b.setPreferredSize(new Dimension(24, 20));
            return b;
        }
        @Override public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) { }
        @Override public void paint(Graphics g, JComponent c) {
            Graphics2D g2 = aa(g);
            g2.setColor(Theme.CARD);
            g2.fillRoundRect(0, 0, c.getWidth() - 1, c.getHeight() - 1, 10, 10);
            g2.dispose();
            super.paint(g, c);
        }
    }

    /** Flat, rounded drop-down list. */
    public static void styleCombo(JComboBox<?> c) {
        c.setUI(new FlatComboUI());
        c.setOpaque(false);
        c.setBorder(new RoundBorder(Theme.FIELD, 10));
        c.setBackground(Theme.CARD);
        c.setForeground(Theme.TEXT);
        c.setFont(Theme.font(Font.PLAIN, 13f));
        c.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                JLabel x = (JLabel) super.getListCellRendererComponent(l, v == null ? "(none)" : v, i, sel, false);
                x.setBorder(new EmptyBorder(5, 8, 5, 8));
                x.setBackground(sel ? Theme.ACCENT_SOFT : Theme.CARD);
                x.setForeground(Theme.TEXT);
                return x;
            }
        });
    }

    // ------------------------------------------------------------------ sidebar
    public static class NavButton extends JToggleButton {
        private final String icon;
        private boolean hover;

        public NavButton(String text, String icon) {
            super(text);
            this.icon = icon;
            setContentAreaFilled(false); setFocusPainted(false); setBorderPainted(false); setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            setPreferredSize(new Dimension(190, 38));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            boolean sel = isSelected();
            if (sel) { g2.setPaint(new GradientPaint(0, 0, new Color(Theme.ACCENT2.getRed(), Theme.ACCENT2.getGreen(), Theme.ACCENT2.getBlue(), 70), getWidth(), 0, new Color(255, 255, 255, 14))); g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12); }
            else if (hover) { g2.setColor(new Color(255, 255, 255, 16)); g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12); }
            if (sel) { g2.setColor(Theme.GOLD); g2.fillRoundRect(0, 9, 4, getHeight() - 18, 4, 4); }
            Color c = sel ? Color.WHITE : new Color(0xAEBBD0);
            Icons.paint(g2, icon, 16, (getHeight() - 18) / 2, 18, c);
            g2.setColor(c);
            g2.setFont(Theme.font(sel ? Font.BOLD : Font.PLAIN, 13.5f));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(getText(), 46, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }

    /** Small vector icons drawn in code, so no image files are needed. */
    public static final class Icons {
        private Icons() { }

        public static void paint(Graphics2D g, String name, int x, int y, int s, Color c) {
            g.setColor(c);
            g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (name) {
                case "dashboard" -> {
                    g.drawRoundRect(x, y + 1, 7, 8, 2, 2); g.drawRoundRect(x + 10, y + 1, 7, 5, 2, 2);
                    g.drawRoundRect(x, y + 12, 7, 5, 2, 2); g.drawRoundRect(x + 10, y + 9, 7, 8, 2, 2);
                }
                case "check" -> { g.drawOval(x, y, 17, 17); g.drawLine(x + 4, y + 9, x + 7, y + 12); g.drawLine(x + 7, y + 12, x + 13, y + 5); }
                case "alert" -> { g.drawLine(x + 8, y, x + 16, y + 15); g.drawLine(x + 16, y + 15, x, y + 15); g.drawLine(x, y + 15, x + 8, y); g.drawLine(x + 8, y + 5, x + 8, y + 10); g.fillOval(x + 7, y + 11, 2, 2); }
                case "search" -> { g.drawOval(x, y, 11, 11); g.drawLine(x + 10, y + 10, x + 16, y + 16); }
                case "sun" -> {
                    g.drawOval(x + 4, y + 4, 9, 9);
                    for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; g.drawLine((int) (x + 8.5 + Math.cos(a) * 7), (int) (y + 8.5 + Math.sin(a) * 7), (int) (x + 8.5 + Math.cos(a) * 9.5), (int) (y + 8.5 + Math.sin(a) * 9.5)); }
                }
                case "moon" -> { g.drawArc(x + 1, y + 1, 15, 15, 60, 240); g.drawArc(x + 5, y + 1, 11, 13, 60, 220); }
                case "backlog" -> {
                    for (int i = 0; i < 3; i++) {
                        int yy = y + 3 + i * 6;
                        g.fillOval(x, yy - 1, 3, 3);
                        g.drawLine(x + 6, yy, x + s, yy);
                    }
                }
                case "kanban" -> {
                    g.drawRoundRect(x, y + 1, 4, s - 4, 2, 2);
                    g.drawRoundRect(x + 7, y + 1, 4, s - 9, 2, 2);
                    g.drawRoundRect(x + 14, y + 1, 4, s - 6, 2, 2);
                }
                case "insights" -> {
                    g.drawLine(x, y, x, y + s - 1); g.drawLine(x, y + s - 1, x + s - 1, y + s - 1);
                    g.drawLine(x + 3, y + s - 6, x + 7, y + 8); g.drawLine(x + 7, y + 8, x + 11, y + 12); g.drawLine(x + 11, y + 12, x + s - 2, y + 3);
                    g.fillOval(x + s - 5, y + 1, 4, 4);
                }
                case "sprint" -> {
                    g.drawArc(x + 1, y + 1, s - 4, s - 4, 40, 270);
                    g.drawLine(x + s - 4, y + 1, x + s - 3, y + 6); g.drawLine(x + s - 4, y + 1, x + s - 9, y + 3);
                    g.drawLine(x + 8, y + 5, x + 8, y + 9); g.drawLine(x + 8, y + 9, x + 11, y + 11);
                }
                case "calendar" -> {
                    g.drawRoundRect(x, y + 2, s - 1, s - 3, 4, 4);
                    g.drawLine(x, y + 7, x + s - 1, y + 7);
                    g.drawLine(x + 5, y, x + 5, y + 4);
                    g.drawLine(x + s - 6, y, x + s - 6, y + 4);
                    g.fillOval(x + 4, y + 10, 3, 3);
                    g.fillOval(x + 10, y + 10, 3, 3);
                }
                case "projects" -> {
                    g.drawRoundRect(x, y + 3, s - 1, s - 5, 3, 3);
                    g.drawLine(x, y + 6, x + 6, y + 6);
                    g.drawLine(x + 1, y + 3, x + 6, y + 3);
                }
                case "team" -> {
                    g.drawOval(x + 1, y, 7, 7);
                    g.drawArc(x - 2, y + 9, 13, 12, 0, 180);
                    g.drawOval(x + 10, y + 2, 5, 5);
                    g.drawArc(x + 8, y + 10, 10, 9, 0, 180);
                }
                default -> {
                    for (int i = 0; i < 3; i++) {
                        int yy = y + 3 + i * 6;
                        g.drawLine(x, yy, x + s, yy);
                        g.setColor(new Color(0x16233A));
                        int kx = x + 3 + (i * 5) % 11;
                        g.fillOval(kx - 1, yy - 3, 7, 7);
                        g.setColor(c);
                        g.drawOval(kx - 1, yy - 3, 7, 7);
                    }
                }
            }
        }
    }
}
