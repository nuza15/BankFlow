package bankflow.ui;

import java.awt.*;
import javax.swing.*;

/** Small message that slides in at the bottom right of a window and fades out by itself. */
public final class Toast {
    public enum Kind { INFO, SUCCESS, WARNING }

    private static JComponent current;

    private Toast() { }

    public static void show(Window owner, String message, Kind kind) {
        if (owner instanceof RootPaneContainer rpc) show(rpc.getLayeredPane(), message, kind);
    }

    public static void show(JLayeredPane layer, String message, Kind kind) {
        if (message == null || message.isBlank()) return;
        if (current != null && current.getParent() != null) { current.getParent().remove(current); layer.repaint(); }
        Color accent = switch (kind) { case SUCCESS -> new Color(0x22A06B); case WARNING -> new Color(0xF0980B); default -> Theme.ACCENT; };
        final float[] alpha = {Charts.ANIMATE ? 0f : 1f};

        JComponent toast = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, Math.min(1f, alpha[0]))));
                int w = getWidth() - 6, h = getHeight() - 8;
                g2.setColor(new Color(0, 0, 0, 40));
                g2.fillRoundRect(3, 5, w, h, 16, 16);
                g2.setColor(Theme.isDark() ? new Color(0x1B2A42) : new Color(0x0F1B2D));
                g2.fillRoundRect(0, 0, w, h, 16, 16);
                g2.setColor(accent);
                g2.fillRoundRect(0, 0, 6, h, 6, 6);
                g2.fillOval(20, h / 2 - 5, 10, 10);
                g2.setColor(Color.WHITE);
                g2.setFont(Theme.font(Font.PLAIN, 13f));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(fit(message, fm, w - 56), 40, (h + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        };
        FontMetrics fm = toast.getFontMetrics(Theme.font(Font.PLAIN, 13f));
        int w = Math.min(layer.getWidth() - 40, Math.max(240, fm.stringWidth(message) + 70));
        toast.setSize(w + 6, 56);
        int x = layer.getWidth() - toast.getWidth() - 22, yEnd = layer.getHeight() - toast.getHeight() - 16;
        toast.setLocation(x, yEnd);
        layer.add(toast, JLayeredPane.POPUP_LAYER);
        current = toast;
        layer.repaint();
        if (!Charts.ANIMATE) return;

        long start = System.currentTimeMillis();
        Timer t = new Timer(16, null);
        t.addActionListener(e -> {
            long el = System.currentTimeMillis() - start;
            float in = Math.min(1f, el / 220f), out = el > 3600 ? Math.max(0f, 1f - (el - 3600) / 350f) : 1f;
            alpha[0] = Math.min(in, out);
            toast.setLocation(x, yEnd + (int) ((1f - in) * 16));
            toast.repaint();
            if (el > 3950 || toast.getParent() == null) {
                t.stop();
                if (toast.getParent() != null) { Container p = toast.getParent(); p.remove(toast); p.repaint(); }
                if (current == toast) current = null;
            }
        });
        t.start();
    }

    private static String fit(String s, FontMetrics fm, int width) {
        if (fm.stringWidth(s) <= width) return s;
        while (s.length() > 4 && fm.stringWidth(s + "…") > width) s = s.substring(0, s.length() - 1);
        return s + "…";
    }
}
