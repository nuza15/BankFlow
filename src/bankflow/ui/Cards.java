package bankflow.ui;

import java.awt.*;
import javax.swing.*;

/** Small building blocks shared by the Dashboard, Insights and Sprint screens. */
final class Cards {
    private Cards() { }

    /** White rounded card with a title, a grey subtitle and a body. */
    static JComponent card(String title, String subtitle, JComponent body) {
        Widgets.RoundedPanel p = new Widgets.RoundedPanel(new BorderLayout(0, 10)).arc(16).pad(16, 18, 16, 18);
        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(title);
        t.setFont(Theme.font(Font.BOLD, 14.5f));
        t.setForeground(Theme.TEXT);
        JLabel s = new JLabel(subtitle);
        s.setFont(Theme.font(Font.PLAIN, 11.5f));
        s.setForeground(Theme.MUTED);
        head.add(t); head.add(s);
        p.add(head, BorderLayout.NORTH);
        p.add(body, BorderLayout.CENTER);
        return p;
    }

    /** Number card: icon badge, big value, label and a small hint. */
    static JComponent kpi(String label, String value, String hint, Color color, String icon) {
        Widgets.RoundedPanel p = new Widgets.RoundedPanel(new BorderLayout(14, 0)).arc(16).pad(14, 16, 14, 16);
        p.add(Widgets.iconBadge(icon, color, 44), BorderLayout.WEST);
        JLabel num = new JLabel(value);
        num.setFont(Theme.font(Font.BOLD, 26f));
        num.setForeground(Theme.TEXT);
        JLabel l = new JLabel(label);
        l.setFont(Theme.font(Font.BOLD, 12.5f));
        l.setForeground(Theme.TEXT);
        JLabel h = new JLabel(hint);
        h.setFont(Theme.font(Font.PLAIN, 11.5f));
        h.setForeground(Theme.MUTED);
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.add(num); box.add(l); box.add(h);
        p.add(box, BorderLayout.CENTER);
        return p;
    }

    /** A row of equally wide cards. */
    static JPanel row(JComponent... cards) {
        JPanel p = new JPanel(new GridLayout(1, cards.length, 12, 0));
        p.setOpaque(false);
        for (JComponent c : cards) p.add(c);
        return p;
    }

    /** A scroll pane that follows the window width, used as the body of the page-style screens. */
    static JScrollPane page(JPanel content) {
        JScrollPane sp = new JScrollPane(content);
        Widgets.thinScroll(sp);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        return sp;
    }
}
