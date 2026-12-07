package bankflow.ui;

import bankflow.data.Database;
import bankflow.model.Status;
import java.awt.*;
import java.util.Arrays;
import java.util.prefs.Preferences;
import javax.swing.*;
import javax.swing.table.*;
import javax.swing.border.*;

/**
 * Colours, fonts and look-and-feel setup shared by the whole application.
 * The palette ("Ledger") is teal and navy with a gold highlight and exists in a light and a dark variant.
 * Colours are plain static fields: call {@link #setDark(boolean)} and then rebuild the windows to switch.
 */
public final class Theme {
    // surfaces
    public static Color BG, CARD, COLUMN, HOVER, ROW_ALT;
    // lines and text
    public static Color BORDER, FIELD, TEXT, MUTED, FAINT;
    // brand
    public static Color ACCENT, ACCENT_DARK, ACCENT2, ACCENT_SOFT, ON_ACCENT, NAVY, NAVY_DARK, GOLD, DANGER;

    private static boolean dark;
    private static Font base;
    private static final Preferences PREFS = Preferences.userNodeForPackage(Theme.class);

    static { apply(false); }

    private Theme() { }

    public static boolean isDark() { return dark; }

    public static void setDark(boolean d) {
        PREFS.putBoolean("dark", d);
        apply(d);
        installLookAndFeelColours();
    }

    private static void apply(boolean d) {
        dark = d;
        if (!d) {
            BG = new Color(0xF2F5F7);      CARD = Color.WHITE;            COLUMN = new Color(0xE8EDF1);
            HOVER = new Color(0xEDF1F5);   ROW_ALT = new Color(0xF8FAFB);
            BORDER = new Color(0xE0E6EC);  FIELD = new Color(0xC9D3DD);
            TEXT = new Color(0x0F1B2D);    MUTED = new Color(0x607085);   FAINT = new Color(0x94A3B8);
            ACCENT = new Color(0x0E7C72);  ACCENT_DARK = new Color(0x0A625A); ACCENT2 = new Color(0x19A89C);
            ACCENT_SOFT = new Color(0xDCF2EE); ON_ACCENT = Color.WHITE;
            NAVY = new Color(0x0B2036);    NAVY_DARK = new Color(0x06121F);
            GOLD = new Color(0xE3B04B);    DANGER = new Color(0xDC4A4F);
        } else {
            BG = new Color(0x0A111C);      CARD = new Color(0x111B2B);    COLUMN = new Color(0x0D1625);
            HOVER = new Color(0x182740);   ROW_ALT = new Color(0x0E1727);
            BORDER = new Color(0x1F2D44);  FIELD = new Color(0x2C3E5A);
            TEXT = new Color(0xE8EEF6);    MUTED = new Color(0x8DA0B8);   FAINT = new Color(0x62748D);
            ACCENT = new Color(0x2DD4BF);  ACCENT_DARK = new Color(0x5EEAD4); ACCENT2 = new Color(0x14B8A6);
            ACCENT_SOFT = new Color(0x123533); ON_ACCENT = new Color(0x04201D);
            NAVY = new Color(0x0D1A2D);    NAVY_DARK = new Color(0x070E19);
            GOLD = new Color(0xEBBB57);    DANGER = new Color(0xF0686C);
        }
    }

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
        apply(PREFS.getBoolean("dark", false));
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels())
                if ("Nimbus".equals(info.getName())) { UIManager.setLookAndFeel(info.getClassName()); break; }
        } catch (Exception ignored) { }
        installLookAndFeelColours();
    }

    private static void installLookAndFeelColours() {
        UIManager.put("defaultFont", base.deriveFont(13f));
        UIManager.put("control", BG);
        UIManager.put("nimbusBase", dark ? new Color(0x2C3E5A) : new Color(0x4A5D78));
        UIManager.put("nimbusBlueGrey", dark ? new Color(0x2C3E5A) : new Color(0xA9B4C6));
        UIManager.put("nimbusFocus", ACCENT);
        UIManager.put("nimbusSelectionBackground", ACCENT);
        UIManager.put("nimbusLightBackground", CARD);
        UIManager.put("text", TEXT);
        UIManager.put("info", CARD);
        UIManager.put("Table.alternateRowColor", ROW_ALT);
        UIManager.put("Table.background", CARD);
        UIManager.put("Table.foreground", TEXT);
        UIManager.put("ScrollPane.background", CARD);
        UIManager.put("ToolTip.background", dark ? new Color(0x2C3E5A) : new Color(0x0F1B2D));
        UIManager.put("ToolTip.foreground", Color.WHITE);
        UIManager.put("OptionPane.background", CARD);
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("Panel.background", BG);
        UIManager.put("Label.foreground", TEXT);
        UIManager.put("CheckBox.foreground", TEXT);
        UIManager.put("RadioButton.foreground", TEXT);
        UIManager.put("TextField.foreground", TEXT);
        UIManager.put("TextArea.foreground", TEXT);
        UIManager.put("PasswordField.foreground", TEXT);
        UIManager.put("List.foreground", TEXT);
        UIManager.put("List.background", CARD);
        UIManager.put("ComboBox.foreground", TEXT);
        UIManager.put("Menu.foreground", TEXT);
        UIManager.put("MenuItem.foreground", TEXT);
        UIManager.put("MenuBar.background", CARD);
        UIManager.put("PopupMenu.background", CARD);
        UIManager.put("Menu.background", CARD);
        UIManager.put("MenuItem.background", CARD);
    }

    private static Font pickFont() {
        String[] wanted = {"Segoe UI", "SF Pro Text", ".AppleSystemUIFont", "Helvetica Neue", "Inter", "Noto Sans", "Ubuntu", "Cantarell", "Open Sans"};
        java.util.Set<String> have = new java.util.HashSet<>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : wanted) if (have.contains(f)) return new Font(f, Font.PLAIN, 13);
        return new Font(Font.SANS_SERIF, Font.PLAIN, 13);
    }

    /** Flat modern look for a table: tall rows, no grid, light header. */
    public static void styleTable(JTable t) {
        t.setRowHeight(40);
        t.setShowGrid(false);
        t.setShowHorizontalLines(true);
        t.setGridColor(BORDER);
        t.setIntercellSpacing(new Dimension(0, 1));
        t.setSelectionBackground(ACCENT_SOFT);
        t.setSelectionForeground(TEXT);
        t.setBackground(CARD);
        t.setFillsViewportHeight(true);
        t.setFocusable(true);
        DefaultTableCellRenderer pad = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean sel, boolean foc, int r, int c) {
                super.getTableCellRendererComponent(tb, v, sel, false, r, c);
                setBorder(new EmptyBorder(0, 12, 0, 12));
                setForeground(TEXT);
                setBackground(rowBackground(sel, r));
                return this;
            }
        };
        t.setDefaultRenderer(Object.class, pad);
        t.setDefaultRenderer(String.class, pad);
        t.setDefaultRenderer(Integer.class, pad);
        JTableHeader h = t.getTableHeader();
        h.setReorderingAllowed(false);
        h.setPreferredSize(new Dimension(10, 38));
        h.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean sel, boolean foc, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(tb, v, false, false, r, c);
                l.setText(String.valueOf(v).toUpperCase());
                l.setFont(font(Font.BOLD, 11f));
                l.setForeground(MUTED);
                l.setBackground(ROW_ALT);
                l.setBorder(new CompoundBorder(new MatteBorder(0, 0, 1, 0, BORDER), new EmptyBorder(0, 12, 0, 12)));
                l.setHorizontalAlignment(SwingConstants.LEFT);
                return l;
            }
        });
    }

    /** Background of a table row: selected, striped or plain. */
    public static Color rowBackground(boolean selected, int row) {
        return selected ? ACCENT_SOFT : (row % 2 == 1 ? ROW_ALT : CARD);
    }

    /** Remembers which table row the mouse is over, so rows can highlight on hover. */
    public static void enableRowHover(JTable t) {
        final int[] hover = {-1};
        java.awt.event.MouseAdapter ma = new java.awt.event.MouseAdapter() {
            @Override public void mouseMoved(java.awt.event.MouseEvent e) {
                int r = t.rowAtPoint(e.getPoint());
                if (r != hover[0]) { hover[0] = r; t.putClientProperty("hoverRow", r); t.repaint(); }
            }
            @Override public void mouseExited(java.awt.event.MouseEvent e) { hover[0] = -1; t.putClientProperty("hoverRow", -1); t.repaint(); }
        };
        t.addMouseMotionListener(ma);
        t.addMouseListener(ma);
    }
}
