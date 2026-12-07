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

    // ------------------------------------------------------------------ line chart (with hover tooltip)
    /** One line of a {@link LineChart}. A null value leaves a gap (for days that have not happened yet). */
    public record Series(String name, List<Double> values, Color color, boolean dashed) { }

    public static class LineChart extends Animated {
        private final List<String> xLabels;
        private final List<Series> series;
        private final String unit;
        private int hover = -1;

        public LineChart(List<String> xLabels, List<Series> series, String unit) {
            this.xLabels = xLabels; this.series = series; this.unit = unit;
            ToolTipManager.sharedInstance().registerComponent(this);
            addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
                @Override public void mouseMoved(java.awt.event.MouseEvent e) { int i = indexAt(e.getX()); if (i != hover) { hover = i; repaint(); } }
            });
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseExited(java.awt.event.MouseEvent e) { hover = -1; repaint(); }
            });
        }

        @Override public Dimension getPreferredSize() { return new Dimension(420, 230); }

        private static final int LEFT = 34, RIGHT = 12, TOP = 30, BOTTOM = 26;

        private double yMax() {
            double m = 1;
            for (Series s : series) for (Double v : s.values()) if (v != null) m = Math.max(m, v);
            double unit = m <= 16 ? 1 : m <= 40 ? 2 : m <= 100 ? 5 : 10;   // four grid lines that always fall on whole numbers
            return Math.max(4 * unit, Math.ceil(m / (4 * unit)) * 4 * unit);
        }

        private int xOf(int i) {
            int n = Math.max(2, xLabels.size());
            return LEFT + (int) ((getWidth() - LEFT - RIGHT) * (i / (double) (n - 1)));
        }

        private int indexAt(int mx) {
            int best = -1, bestD = Integer.MAX_VALUE;
            for (int i = 0; i < xLabels.size(); i++) { int d = Math.abs(xOf(i) - mx); if (d < bestD) { bestD = d; best = i; } }
            return bestD <= Math.max(14, (getWidth() - LEFT - RIGHT) / Math.max(1, xLabels.size()) ) ? best : -1;
        }

        @Override public String getToolTipText(java.awt.event.MouseEvent e) {
            int i = indexAt(e.getX());
            if (i < 0) return null;
            StringBuilder sb = new StringBuilder("<html><b>").append(xLabels.get(i)).append("</b>");
            for (Series s : series) {
                Double v = i < s.values().size() ? s.values().get(i) : null;
                if (v != null) sb.append("<br>").append(s.name()).append(": ").append(fmt(v)).append(unit.isEmpty() ? "" : " " + unit);
            }
            return sb.append("</html>").toString();
        }

        private static String fmt(double v) { return Math.abs(v - Math.rint(v)) < 0.05 ? String.valueOf((int) Math.rint(v)) : String.format("%.1f", v); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            int w = getWidth(), h = getHeight();
            int plotH = h - TOP - BOTTOM, plotW = w - LEFT - RIGHT;
            double max = yMax();
            // legend
            int lx = LEFT;
            g2.setFont(Theme.font(Font.PLAIN, 11.5f));
            for (Series s : series) {
                g2.setColor(s.color());
                g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, s.dashed() ? new float[]{5, 4} : null, 0));
                g2.drawLine(lx, 12, lx + 18, 12);
                g2.setColor(Theme.MUTED);
                g2.drawString(s.name(), lx + 24, 16);
                lx += 24 + g2.getFontMetrics().stringWidth(s.name()) + 18;
            }
            // grid and y labels
            g2.setStroke(new BasicStroke(1f));
            for (int i = 0; i <= 4; i++) {
                int yy = TOP + plotH * i / 4;
                g2.setColor(Theme.BORDER);
                g2.drawLine(LEFT, yy, w - RIGHT, yy);
                g2.setColor(Theme.MUTED);
                g2.setFont(Theme.font(Font.PLAIN, 10.5f));
                String l = fmt(max * (4 - i) / 4);
                g2.drawString(l, LEFT - 6 - g2.getFontMetrics().stringWidth(l), yy + 4);
            }
            // x labels (every k-th so they never overlap)
            int every = Math.max(1, (int) Math.ceil(xLabels.size() / Math.max(1.0, plotW / 56.0)));
            g2.setColor(Theme.MUTED);
            for (int i = 0; i < xLabels.size(); i += every) {
                String l = xLabels.get(i);
                g2.drawString(l, xOf(i) - g2.getFontMetrics().stringWidth(l) / 2, h - 8);
            }
            // lines, revealed from left to right while animating
            Shape oldClip = g2.getClip();
            g2.setClip(new Rectangle(0, 0, LEFT + (int) (plotW * progress) + 4, h));
            boolean first = true;
            for (Series s : series) {
                java.awt.geom.Path2D.Float path = new java.awt.geom.Path2D.Float();
                boolean started = false;
                int lastX = 0, firstX = 0;
                for (int i = 0; i < s.values().size(); i++) {
                    Double v = s.values().get(i);
                    if (v == null) continue;
                    float px = xOf(i), py = (float) (TOP + plotH - plotH * v / max);
                    if (!started) { path.moveTo(px, py); started = true; firstX = (int) px; } else path.lineTo(px, py);
                    lastX = (int) px;
                }
                if (!started) continue;
                if (first && !s.dashed()) {
                    java.awt.geom.Path2D.Float area = new java.awt.geom.Path2D.Float(path);
                    area.lineTo(lastX, TOP + plotH); area.lineTo(firstX, TOP + plotH); area.closePath();
                    g2.setPaint(new GradientPaint(0, TOP, new Color(s.color().getRed(), s.color().getGreen(), s.color().getBlue(), 70), 0, TOP + plotH, new Color(s.color().getRed(), s.color().getGreen(), s.color().getBlue(), 0)));
                    g2.fill(area);
                }
                g2.setColor(s.color());
                g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, s.dashed() ? new float[]{6, 5} : null, 0));
                g2.draw(path);
                first = false;
            }
            g2.setClip(oldClip);
            // hover marker
            if (hover >= 0 && progress >= 1f) {
                int hx = xOf(hover);
                g2.setColor(Theme.BORDER);
                g2.setStroke(new BasicStroke(1f));
                g2.drawLine(hx, TOP, hx, TOP + plotH);
                for (Series s : series) {
                    Double v = hover < s.values().size() ? s.values().get(hover) : null;
                    if (v == null) continue;
                    int py = (int) (TOP + plotH - plotH * v / max);
                    g2.setColor(Theme.CARD);
                    g2.fillOval(hx - 5, py - 5, 10, 10);
                    g2.setColor(s.color());
                    g2.setStroke(new BasicStroke(2.2f));
                    g2.drawOval(hx - 5, py - 5, 10, 10);
                }
            }
            g2.dispose();
        }
    }

    // ------------------------------------------------------------------ heat map (weeks x weekdays)
    public static class Heatmap extends Animated {
        private final int[][] values;           // [row][column]
        private final List<String> rowLabels, colLabels;
        private final java.util.function.BiFunction<Integer, Integer, String> tip;
        private final int max;
        private static final int LEFT = 34, TOP = 18, GAP = 4;

        public Heatmap(int[][] values, List<String> rowLabels, List<String> colLabels, java.util.function.BiFunction<Integer, Integer, String> tip) {
            this.values = values; this.rowLabels = rowLabels; this.colLabels = colLabels; this.tip = tip;
            int m = 1;
            for (int[] r : values) for (int v : r) m = Math.max(m, v);
            this.max = m;
            ToolTipManager.sharedInstance().registerComponent(this);
        }

        @Override public Dimension getPreferredSize() { return new Dimension(420, 7 * 22 + TOP + 34); }

        private int cell() {
            int cols = colLabels.size(), rows = rowLabels.size();
            int byW = (getWidth() - LEFT) / Math.max(1, cols) - GAP;
            int byH = (getHeight() - TOP - 30) / Math.max(1, rows) - GAP;
            return Math.max(8, Math.min(26, Math.min(byW, byH)));
        }

        @Override public String getToolTipText(java.awt.event.MouseEvent e) {
            int c = cell();
            int col = (e.getX() - LEFT) / (c + GAP), row = (e.getY() - TOP) / (c + GAP);
            if (e.getX() < LEFT || e.getY() < TOP || col < 0 || col >= colLabels.size() || row < 0 || row >= rowLabels.size()) return null;
            if ((e.getX() - LEFT) % (c + GAP) >= c || (e.getY() - TOP) % (c + GAP) >= c) return null;
            return tip.apply(row, col);
        }

        private Color shade(int v) {
            if (v <= 0) return Theme.isDark() ? new Color(0x1A2740) : new Color(0xE6ECF1);
            double f = Math.min(1.0, 0.28 + 0.72 * v / max);
            Color base = Theme.ACCENT;
            Color bg = Theme.CARD;
            return new Color((int) (bg.getRed() + (base.getRed() - bg.getRed()) * f), (int) (bg.getGreen() + (base.getGreen() - bg.getGreen()) * f), (int) (bg.getBlue() + (base.getBlue() - bg.getBlue()) * f));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            int c = cell();
            g2.setFont(Theme.font(Font.PLAIN, 10.5f));
            for (int r = 0; r < rowLabels.size(); r++) {
                g2.setColor(Theme.MUTED);
                g2.drawString(rowLabels.get(r), 0, TOP + r * (c + GAP) + c / 2 + 4);
            }
            int every = Math.max(1, (int) Math.ceil(40.0 / (c + GAP)));
            for (int col = 0; col < colLabels.size(); col++) {
                if (col % every == 0) { g2.setColor(Theme.MUTED); g2.drawString(colLabels.get(col), LEFT + col * (c + GAP), 11); }
                for (int r = 0; r < rowLabels.size(); r++) {
                    int v = values[r][col];
                    if (v < 0) continue;   // day that does not exist (before the first or after the last date)
                    g2.setColor(shade((int) (v * progress)));
                    g2.fillRoundRect(LEFT + col * (c + GAP), TOP + r * (c + GAP), c, c, 6, 6);
                }
            }
            // legend
            int ly = TOP + rowLabels.size() * (c + GAP) + 6;
            int lx = getWidth() - 5 * 16 - 70;
            g2.setColor(Theme.MUTED);
            g2.drawString("Less", lx, ly + 11);
            int x = lx + 30;
            for (int i = 0; i < 5; i++) { g2.setColor(shade(i == 0 ? 0 : (int) Math.ceil(max * i / 4.0))); g2.fillRoundRect(x + i * 16, ly, 12, 12, 4, 4); }
            g2.setColor(Theme.MUTED);
            g2.drawString("More", x + 5 * 16 + 4, ly + 11);
            g2.dispose();
        }
    }

    // ------------------------------------------------------------------ stacked horizontal bars
    public record StackRow(String label, List<Slice> parts) { }

    public static class StackedBars extends Animated {
        private final List<StackRow> rows;
        private static final int LABEL_W = 120, ROW_H = 34, TOP = 22;

        public StackedBars(List<StackRow> rows) {
            this.rows = rows;
            ToolTipManager.sharedInstance().registerComponent(this);
        }

        @Override public Dimension getPreferredSize() { return new Dimension(420, TOP + rows.size() * ROW_H + 6); }

        private double maxTotal() { return Math.max(1, rows.stream().mapToDouble(r -> r.parts().stream().mapToDouble(Slice::value).sum()).max().orElse(1)); }

        @Override public String getToolTipText(java.awt.event.MouseEvent e) {
            int r = (e.getY() - TOP) / ROW_H;
            if (r < 0 || r >= rows.size() || e.getX() < LABEL_W) return null;
            double scale = (getWidth() - LABEL_W - 8) / maxTotal();
            double x = LABEL_W;
            for (Slice p : rows.get(r).parts()) {
                double wd = p.value() * scale;
                if (e.getX() >= x && e.getX() < x + wd) return "<html><b>" + rows.get(r).label() + "</b><br>" + p.label() + ": " + (int) p.value() + "</html>";
                x += wd;
            }
            return null;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            double scale = (getWidth() - LABEL_W - 8) / maxTotal() * progress;
            if (!rows.isEmpty()) {
                int lx = LABEL_W;
                g2.setFont(Theme.font(Font.PLAIN, 11.5f));
                for (Slice p : rows.get(0).parts()) {
                    g2.setColor(p.color());
                    g2.fillRoundRect(lx, 4, 10, 10, 4, 4);
                    g2.setColor(Theme.MUTED);
                    g2.drawString(p.label(), lx + 16, 14);
                    lx += 16 + g2.getFontMetrics().stringWidth(p.label()) + 18;
                }
            }
            int y = TOP;
            for (StackRow r : rows) {
                g2.setColor(Theme.TEXT);
                g2.setFont(Theme.font(Font.PLAIN, 12.5f));
                String name = r.label();
                FontMetrics fm = g2.getFontMetrics();
                while (fm.stringWidth(name) > LABEL_W - 10 && name.length() > 3) name = name.substring(0, name.length() - 2);
                if (!name.equals(r.label())) name += "\u2026";
                g2.drawString(name, 0, y + 20);
                double x = LABEL_W;
                for (int i = 0; i < r.parts().size(); i++) {
                    Slice p = r.parts().get(i);
                    double wd = p.value() * scale;
                    if (wd <= 0) continue;
                    g2.setColor(p.color());
                    g2.fill(new RoundRectangle2D.Double(x, y + 6, Math.max(wd - 2, 2), 20, 7, 7));
                    if (wd > 22 && progress > 0.8f) {
                        g2.setColor(Color.WHITE);
                        g2.setFont(Theme.font(Font.BOLD, 11f));
                        String v = String.valueOf((int) p.value());
                        g2.drawString(v, (int) (x + (wd - 2 - g2.getFontMetrics().stringWidth(v)) / 2), y + 20);
                    }
                    x += wd;
                }
                y += ROW_H;
            }
            g2.dispose();
        }
    }
}
