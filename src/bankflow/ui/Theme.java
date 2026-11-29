package bankflow.ui;

import bankflow.data.Database;
import bankflow.model.Status;
import java.awt.*;
import java.util.Arrays;
import javax.swing.*;
import javax.swing.table.*;
import javax.swing.border.*;

/** Colours, fonts and look-and-feel setup shared by the whole application. */
public final class Theme {
    public static final Color BG = new Color(0xF4F6FA);
    public static final Color CARD = Color.WHITE;
    public static final Color BORDER = new Color(0xE1E6EE);
    public static final Color FIELD = new Color(0xCCD3DF);
    public static final Color TEXT = new Color(0x1F2937);
    public static final Color MUTED = new Color(0x6B7280);
    public static final Color ACCENT = new Color(0x2F6BDB);
    public static final Color ACCENT_DARK = new Color(0x2457B8);
    public static final Color ACCENT_SOFT = new Color(0xE6EEFF);
    public static final Color NAVY = new Color(0x16233A);
    public static final Color NAVY_DARK = new Color(0x0D1626);
    public static final Color GOLD = new Color(0xF2B544);
    public static final Color COLUMN = new Color(0xECEFF5);
    public static final Color DANGER = new Color(0xE5484D);

    private static Font base;

    private Theme() { }

    public static Font font(int style, float size) { return base.deriveFont(style, size); }

    public static Color statusColor(Database db, Status s) {
        if (s == null) return MUTED;
        if (s.equals(db.todo())) return new Color(0x64748B);
        if (s.equals(db.inProgress())) return new Color(0x3B82F6);
        if (s.equals(db.completed())) return new Color(0x22A06B);
        return new Color(0x8B5CF6);
    }

    /** Installs Nimbus with the BankFlow colours and font. Call once before creating any window. */
    public static void install() {
        base = pickFont();
        UIManager.put("defaultFont", base.deriveFont(13f));
        UIManager.put("control", BG);
        UIManager.put("nimbusBase", new Color(0x4A5D78));
        UIManager.put("nimbusBlueGrey", new Color(0xA9B4C6));
        UIManager.put("nimbusFocus", ACCENT);
        UIManager.put("nimbusSelectionBackground", ACCENT);
        UIManager.put("nimbusLightBackground", Color.WHITE);
        UIManager.put("text", TEXT);
        UIManager.put("Table.alternateRowColor", new Color(0xFAFBFD));
        UIManager.put("Table.background", Color.WHITE);
        UIManager.put("ScrollPane.background", Color.WHITE);
        UIManager.put("ToolTip.background", new Color(0x1F2937));
        UIManager.put("ToolTip.foreground", Color.WHITE);
        UIManager.put("OptionPane.background", Color.WHITE);
        UIManager.put("Panel.background", BG);
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels())
                if ("Nimbus".equals(info.getName())) { UIManager.setLookAndFeel(info.getClassName()); return; }
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) { }
    }

    private static Font pickFont() {
        String[] wanted = {"Segoe UI", "SF Pro Text", ".AppleSystemUIFont", "Helvetica Neue", "Inter", "Noto Sans", "Ubuntu", "Cantarell", "Open Sans"};
        java.util.Set<String> have = new java.util.HashSet<>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : wanted) if (have.contains(f)) return new Font(f, Font.PLAIN, 13);
        return new Font(Font.SANS_SERIF, Font.PLAIN, 13);
    }

    /** Flat modern look for a table: tall rows, no grid, light header. */
    public static void styleTable(JTable t) {
        t.setRowHeight(38);
        t.setShowGrid(false);
        t.setShowHorizontalLines(true);
        t.setGridColor(new Color(0xEEF1F5));
        t.setIntercellSpacing(new Dimension(0, 1));
        t.setSelectionBackground(ACCENT_SOFT);
        t.setSelectionForeground(TEXT);
        t.setFillsViewportHeight(true);
        t.setFocusable(true);
        DefaultTableCellRenderer pad = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean sel, boolean foc, int r, int c) {
                super.getTableCellRendererComponent(tb, v, sel, false, r, c);
                setBorder(new EmptyBorder(0, 12, 0, 12));
                setForeground(TEXT);
                setBackground(sel ? ACCENT_SOFT : (r % 2 == 1 ? new Color(0xFAFBFD) : Color.WHITE));
                return this;
            }
        };
        t.setDefaultRenderer(Object.class, pad);
        t.setDefaultRenderer(String.class, pad);
        t.setDefaultRenderer(Integer.class, pad);
        JTableHeader h = t.getTableHeader();
        h.setReorderingAllowed(false);
        h.setPreferredSize(new Dimension(10, 36));
        h.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean sel, boolean foc, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, false, false, r, c);
                l.setText(String.valueOf(v).toUpperCase());
                l.setFont(font(Font.BOLD, 11f));
                l.setForeground(MUTED);
                l.setBackground(new Color(0xF7F8FB));
                l.setBorder(new CompoundBorder(new MatteBorder(0, 0, 1, 0, BORDER), new EmptyBorder(0, 12, 0, 12)));
                l.setHorizontalAlignment(SwingConstants.LEFT);
                return l;
            }
        });
    }
}
