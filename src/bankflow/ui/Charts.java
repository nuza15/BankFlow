package bankflow.ui;

import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import javax.swing.*;

/** Small chart components drawn with Java2D (no chart library). They animate in when they first appear. */
public final class Charts {
    /** Set to false for screenshots and tests so charts render in their final state immediately. */
    public static boolean ANIMATE = true;

    private Charts() { }

    public record Slice(String label, double value, Color color) { }

    private static Graphics2D aa(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    /** Base class: runs a 0..1 progress value with ease-out when the component is shown. */
    private abstract static class Animated extends JComponent {
        protected float progress = ANIMATE ? 0f : 1f;
        private Timer timer;
        private long started;

        Animated() { setOpaque(false); }

        /** Keeps the height when the layout runs out of width (otherwise the chart would collapse). */
        @Override public Dimension getMinimumSize() { return new Dimension(150, getPreferredSize().height); }

        @Override public void addNotify() {
            super.addNotify();
            if (!ANIMATE) { progress = 1f; return; }
            progress = 0f;
            started = System.currentTimeMillis();
            timer = new Timer(16, e -> {
                float t = Math.min(1f, (System.currentTimeMillis() - started) / 750f);
                progress = 1f - (float) Math.pow(1 - t, 3);
                repaint();
                if (t >= 1f) timer.stop();
            });
            timer.start();
        }

        @Override public void removeNotify() {
            if (timer != null) timer.stop();
            super.removeNotify();
        }
    }

    // ------------------------------------------------------------------ donut
    public static class Donut extends Animated {
        private final List<Slice> slices;
        private final String centerBig, centerSmall;

        public Donut(List<Slice> slices, String centerBig, String centerSmall) {
            this.slices = slices; this.centerBig = centerBig; this.centerSmall = centerSmall;
        }

        @Override public Dimension getPreferredSize() { return new Dimension(300, 170); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            int d = Math.max(60, Math.min(Math.min(getHeight() - 8, 150), (int) (getWidth() * 0.46)));
            int x = 6, y = (getHeight() - d) / 2;
            float thick = 20f;
            double total = slices.stream().mapToDouble(Slice::value).sum();
            g2.setStroke(new BasicStroke(thick, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            Shape ring = new Ellipse2D.Double(x + thick / 2, y + thick / 2, d - thick, d - thick);
            g2.setColor(Theme.BORDER);
            g2.draw(ring);
            if (total > 0) {
                double angle = 90;
                int nonZero = (int) slices.stream().filter(s -> s.value() > 0).count();
                double gap = nonZero > 1 ? 3 : 0;
                for (Slice s : slices) {
                    if (s.value() <= 0) continue;
                    double sweep = -(360.0 * s.value() / total - gap) * progress;
                    g2.setColor(s.color());
                    g2.draw(new Arc2D.Double(x + thick / 2, y + thick / 2, d - thick, d - thick, angle - gap / 2, sweep, Arc2D.OPEN));
                    angle += -(360.0 * s.value() / total) * progress;
                }
            }
            g2.setColor(Theme.TEXT);
            g2.setFont(Theme.font(Font.BOLD, 28f));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(centerBig, x + (d - fm.stringWidth(centerBig)) / 2, y + d / 2 + 4);
            g2.setColor(Theme.MUTED);
            g2.setFont(Theme.font(Font.PLAIN, 11.5f));
            fm = g2.getFontMetrics();
            g2.drawString(centerSmall, x + (d - fm.stringWidth(centerSmall)) / 2, y + d / 2 + 22);
            // legend
            int lx = x + d + 22, ly = y + Math.max(8, (d - slices.size() * 26) / 2) + 14;
            for (Slice s : slices) {
                g2.setColor(s.color());
                g2.fillRoundRect(lx, ly - 9, 10, 10, 4, 4);
                g2.setColor(Theme.TEXT);
                g2.setFont(Theme.font(Font.PLAIN, 12.5f));
                g2.drawString(s.label(), lx + 18, ly);
                g2.setColor(Theme.MUTED);
                g2.setFont(Theme.font(Font.BOLD, 12.5f));
                String v = String.valueOf((int) s.value());
                g2.drawString(v, getWidth() - 8 - g2.getFontMetrics().stringWidth(v), ly);
                ly += 26;
            }
            g2.dispose();
        }
    }

    // ------------------------------------------------------------------ vertical columns
    public static class Columns extends Animated {
        private final List<String> labels;
        private final List<Integer> values;
        private final int highlight;

        public Columns(List<String> labels, List<Integer> values, int highlight) {
            this.labels = labels; this.values = values; this.highlight = highlight;
        }

        @Override public Dimension getPreferredSize() { return new Dimension(320, 170); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            int n = values.size();
            int max = Math.max(1, values.stream().mapToInt(Integer::intValue).max().orElse(1));
            int w = getWidth(), h = getHeight(), top = 22, bottom = 26;
            int slot = w / n, bw = Math.min(30, slot - 14);
            g2.setColor(Theme.BORDER);
            for (int i = 0; i <= 3; i++) { int yy = top + (h - top - bottom) * i / 3; g2.drawLine(0, yy, w, yy); }
            for (int i = 0; i < n; i++) {
                int bh = (int) ((h - top - bottom) * values.get(i) / (double) max * progress);
                int bx = i * slot + (slot - bw) / 2, by = h - bottom - bh;
                boolean hl = i == highlight;
                if (bh > 0) {
                    g2.setPaint(hl ? new GradientPaint(0, by, Theme.ACCENT2, 0, by + bh, Theme.ACCENT)
                            : new GradientPaint(0, by, UiUtil.tint(Theme.ACCENT, 0.35), 0, by + bh, UiUtil.tint(Theme.ACCENT, 0.6)));
                    g2.fill(new RoundRectangle2D.Double(bx, by, bw, bh + 6, 9, 9));
                    g2.setColor(Theme.CARD);
                    g2.fillRect(bx - 1, h - bottom, bw + 2, 8);
                }
                g2.setColor(hl ? Theme.TEXT : Theme.MUTED);
                g2.setFont(Theme.font(hl ? Font.BOLD : Font.PLAIN, 10.5f));
                FontMetrics fm = g2.getFontMetrics();
                String l = labels.get(i);
                g2.drawString(l, bx + (bw - fm.stringWidth(l)) / 2, h - 8);
                if (progress > 0.7f) {
                    String v = String.valueOf(values.get(i));
                    g2.setFont(Theme.font(Font.BOLD, 11.5f));
                    fm = g2.getFontMetrics();
                    g2.setColor(hl ? Theme.ACCENT : Theme.MUTED);
                    g2.drawString(v, bx + (bw - fm.stringWidth(v)) / 2, by - 5);
                }
            }
            g2.dispose();
        }
    }

    // ------------------------------------------------------------------ horizontal bars
    public static class HBars extends Animated {
        private final List<Slice> rows;

        public HBars(List<Slice> rows) { this.rows = rows; }

        @Override public Dimension getPreferredSize() { return new Dimension(320, Math.max(60, rows.size() * 32 + 8)); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            double max = Math.max(1, rows.stream().mapToDouble(Slice::value).max().orElse(1));
            int labelW = 112, valueW = 28, y = 4;
            for (Slice r : rows) {
                g2.setColor(Theme.TEXT);
                g2.setFont(Theme.font(Font.PLAIN, 12.5f));
                String name = r.label();
                FontMetrics fm = g2.getFontMetrics();
                while (fm.stringWidth(name) > labelW - 8 && name.length() > 3) name = name.substring(0, name.length() - 2);
                if (!name.equals(r.label())) name += "…";
                g2.drawString(name, 0, y + 16);
                int trackX = labelW, trackW = getWidth() - labelW - valueW;
                g2.setColor(Theme.BORDER);
                g2.fillRoundRect(trackX, y + 7, trackW, 10, 10, 10);
                int bw = (int) (trackW * (r.value() / max) * progress);
                if (bw > 0) {
                    g2.setPaint(new GradientPaint(trackX, 0, r.color(), trackX + Math.max(bw, 1), 0, UiUtil.tint(r.color(), 0.0)));
                    g2.fillRoundRect(trackX, y + 7, Math.max(10, bw), 10, 10, 10);
                }
                g2.setColor(Theme.MUTED);
                g2.setFont(Theme.font(Font.BOLD, 12.5f));
                String v = String.valueOf((int) r.value());
                g2.drawString(v, getWidth() - g2.getFontMetrics().stringWidth(v), y + 16);
                y += 32;
            }
            g2.dispose();
        }
    }
}
