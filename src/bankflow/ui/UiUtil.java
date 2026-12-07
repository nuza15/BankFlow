package bankflow.ui;

import bankflow.model.*;
import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.dnd.DragSource;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.*;

public final class UiUtil {
    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");
    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm");

    private UiUtil() { }

    /** A panel that always matches the width of the scroll pane it is in (no horizontal scrolling). */
    public static class WidthTrackingPanel extends JPanel implements Scrollable {
        public WidthTrackingPanel(LayoutManager lm) { super(lm); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 64; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    public static Color priorityColor(Priority p) {
        switch (p) {
            case HIGH: return new Color(0xE5484D);
            case MEDIUM: return new Color(0xF0980B);
            default: return new Color(0x30A46C);
        }
    }

    /** Mixes a colour toward the card background (white in light mode, dark navy in dark mode). */
    public static Color tint(Color c, double amount) {
        Color t = Theme.isDark() ? Theme.CARD : Color.WHITE;
        amount = Theme.isDark() ? Math.min(0.88, amount + 0.02) : amount;
        int r = (int) (c.getRed() + (t.getRed() - c.getRed()) * amount);
        int g = (int) (c.getGreen() + (t.getGreen() - c.getGreen()) * amount);
        int b = (int) (c.getBlue() + (t.getBlue() - c.getBlue()) * amount);
        return new Color(r, g, b);
    }

    /** Readable text colour for a label on a tinted background of colour c. */
    public static Color pillText(Color c) { return Theme.isDark() ? tint(c, 0.25) : c.darker(); }

    public static String duration(int minutes) {
        int h = minutes / 60, m = minutes % 60;
        if (h == 0) return m + "m";
        return m == 0 ? h + "h" : h + "h " + m + "m";
    }

    public static void showError(Component parent, Exception ex) {
        JOptionPane.showMessageDialog(parent, ex.getMessage() == null ? ex.toString() : ex.getMessage(), "BankFlow", JOptionPane.WARNING_MESSAGE);
    }

    /** The BankFlow logo: a teal rounded square with three rising bars and a gold coin. */
    public static Image appIcon() { return logo(64); }

    public static BufferedImage logo(int size) {
        double k = size / 64.0;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(k, k);
        g.setPaint(new GradientPaint(0, 0, new Color(0x19A89C), 64, 64, new Color(0x0A625A)));
        g.fillRoundRect(1, 1, 62, 62, 18, 18);
        g.setColor(new Color(255, 255, 255, 235));
        g.fillRoundRect(14, 36, 9, 14, 3, 3);
        g.fillRoundRect(27, 27, 9, 23, 3, 3);
        g.fillRoundRect(40, 16, 9, 34, 3, 3);
        g.setColor(new Color(0xF2C14E));
        g.fillOval(38, 6, 14, 14);
        g.setColor(new Color(0xB98A1E));
        g.setStroke(new BasicStroke(1.5f));
        g.drawOval(38, 6, 14, 14);
        g.dispose();
        return img;
    }

    // ------------------------------------------------------------------ drag and drop
    public record Payload(int taskId, LocalDate day) {
        public static String encode(Task t, LocalDate day) { return t.getId() + "|" + day; }
        public static Payload parse(String s) {
            String[] p = s.split("\\|");
            return new Payload(Integer.parseInt(p[0]), LocalDate.parse(p[1]));
        }
    }

    /** Makes a component draggable; drops over it are forwarded to {@code dropForward}. */
    public static void makeDraggable(JComponent comp, Supplier<String> payload, JComponent dropForward) {
        comp.setTransferHandler(new TransferHandler() {
            @Override public int getSourceActions(JComponent c) { return MOVE; }
            @Override protected Transferable createTransferable(JComponent c) { return new StringSelection(payload.get()); }
            @Override public boolean canImport(TransferSupport s) {
                return dropForward != null && dropForward.getTransferHandler() != null && dropForward.getTransferHandler().canImport(s);
            }
            @Override public boolean importData(TransferSupport s) {
                return dropForward != null && dropForward.getTransferHandler() != null && dropForward.getTransferHandler().importData(s);
            }
        });
        MouseAdapter ma = new MouseAdapter() {
            Point start;
            @Override public void mousePressed(MouseEvent e) { start = e.getPoint(); }
            @Override public void mouseDragged(MouseEvent e) {
                if (start != null && start.distance(e.getPoint()) > 6) {
                    if (DragSource.isDragImageSupported() && comp.getWidth() > 0 && comp.getHeight() > 0) {
                        BufferedImage ghost = new BufferedImage(comp.getWidth(), comp.getHeight(), BufferedImage.TYPE_INT_ARGB);
                        Graphics2D gg = ghost.createGraphics();
                        gg.setComposite(AlphaComposite.SrcOver.derive(0.82f));
                        comp.paint(gg);
                        gg.dispose();
                        comp.getTransferHandler().setDragImage(ghost);
                        comp.getTransferHandler().setDragImageOffset(new Point(start.x, start.y));
                    }
                    comp.getTransferHandler().exportAsDrag(comp, e, TransferHandler.MOVE);
                    start = null;
                }
            }
        };
        comp.addMouseListener(ma);
        comp.addMouseMotionListener(ma);
    }

    public static void makeDropTarget(JComponent comp, Consumer<Payload> onDrop) {
        comp.setTransferHandler(new TransferHandler() {
            @Override public boolean canImport(TransferSupport s) { return s.isDataFlavorSupported(DataFlavor.stringFlavor); }
            @Override public boolean importData(TransferSupport s) {
                if (!canImport(s)) return false;
                try {
                    Payload p = Payload.parse((String) s.getTransferable().getTransferData(DataFlavor.stringFlavor));
                    SwingUtilities.invokeLater(() -> onDrop.accept(p));
                    return true;
                } catch (Exception e) { return false; }
            }
        });
    }

    public static void onDoubleClick(Component c, Runnable r) {
        c.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) r.run();
            }
        });
    }

    public static void onPopup(Component c, Supplier<JPopupMenu> menu) {
        c.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { maybe(e); }
            @Override public void mouseReleased(MouseEvent e) { maybe(e); }
            private void maybe(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    JPopupMenu m = menu.get();
                    if (m != null) m.show(e.getComponent(), e.getX(), e.getY());
                }
            }
        });
    }
}
