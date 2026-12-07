package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.*;

/** Administrator screen: team members, approval of new accounts, password reset. */
public class TeamPanel extends JPanel implements Refreshable {
    private final AppContext ctx;
    private final List<User> rows = new ArrayList<>();
    private final String[] cols = {"Name", "Username", "Email", "Role", "Account"};
    private final AbstractTableModel model = new AbstractTableModel() {
        public int getRowCount() { return rows.size(); }
        public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }
        public Object getValueAt(int r, int c) {
            User u = rows.get(r);
            return switch (c) { case 0 -> u.getFullName(); case 1 -> u.getUsername(); case 2 -> u.getEmail(); case 3 -> u.getRole(); default -> u.isActive() ? "Active" : "Pending"; };
        }
    };
    private final JTable table = new JTable(model);

    public TeamPanel(AppContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout());
        setOpaque(false);
        setBorder(new EmptyBorder(18, 22, 14, 22));
        Widgets.AppButton add = new Widgets.AppButton("+ New member").primary(), edit = new Widgets.AppButton("Edit"),
                toggle = new Widgets.AppButton("Approve / Deactivate"), reset = new Widgets.AppButton("Reset password");
        add.addActionListener(e -> create()); edit.addActionListener(e -> edit());
        toggle.addActionListener(e -> toggle()); reset.addActionListener(e -> reset());
        add(Widgets.header("Team", "Members, roles and account approval", Widgets.buttonRow(edit, toggle, reset, add)), BorderLayout.NORTH);
        Theme.styleTable(table);
        table.setAutoCreateRowSorter(true);
        table.getColumnModel().getColumn(0).setCellRenderer((t, v, sel, foc, r, c) -> {
            User u = rows.get(t.convertRowIndexToModel(r));
            JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 3));
            p.setOpaque(true);
            p.setBackground(sel ? Theme.ACCENT_SOFT : (r % 2 == 1 ? new Color(0xFAFBFD) : Color.WHITE));
            p.add(new Widgets.AvatarIcon(u, 26));
            p.add(new JLabel(u.getFullName()));
            return p;
        });
        table.getColumnModel().getColumn(4).setCellRenderer((t, v, sel, foc, r, c) -> {
            JPanel p = new JPanel(new GridBagLayout());
            p.setOpaque(true);
            p.setBackground(sel ? Theme.ACCENT_SOFT : (r % 2 == 1 ? new Color(0xFAFBFD) : Color.WHITE));
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(0, 12, 0, 0); gc.anchor = GridBagConstraints.WEST;
            boolean active = "Active".equals(v);
            p.add(Widgets.Pill.colored(String.valueOf(v), active ? new Color(0x22A06B) : new Color(0xF0980B)), gc);
            return p;
        });
        table.getColumnModel().getColumn(0).setPreferredWidth(230);
        UiUtil.onDoubleClick(table, this::edit);
        add(Widgets.tableCard(table), BorderLayout.CENTER);
        JLabel hint = new JLabel("New accounts requested on the login screen stay pending until you approve them here.");
        hint.setForeground(Theme.MUTED);
        hint.setFont(Theme.font(Font.PLAIN, 12f));
        hint.setBorder(new EmptyBorder(8, 4, 0, 0));
        add(hint, BorderLayout.SOUTH);
        refresh();
    }

    private User selected() {
        int r = table.getSelectedRow();
        return r < 0 ? null : rows.get(table.convertRowIndexToModel(r));
    }

    private void create() {
        JTextField name = new JTextField(22), user = new JTextField(22), mail = new JTextField(22);
        JPasswordField pw = new JPasswordField(22);
        Widgets.style(name); Widgets.style(user); Widgets.style(mail); Widgets.style(pw);
        JComboBox<String> role = new JComboBox<>(new String[]{"Team Member", "Administrator"});
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 4));
        p.add(new JLabel("Full name *")); p.add(name); p.add(new JLabel("Username *")); p.add(user);
        p.add(new JLabel("Email")); p.add(mail); p.add(new JLabel("Initial password * (min. 6 characters)")); p.add(pw);
        p.add(new JLabel("Role")); p.add(role);
        if (JOptionPane.showConfirmDialog(this, p, "New team member", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
            ctx.admin().createUser(name.getText(), user.getText(), mail.getText(), new String(pw.getPassword()), role.getSelectedIndex() == 1, ctx.user());
            ctx.refreshAll();
        } catch (RuntimeException ex) { UiUtil.showError(this, ex); }
    }

    private void edit() {
        User u = selected();
        if (u == null) return;
        JTextField name = new JTextField(u.getFullName(), 22), mail = new JTextField(u.getEmail(), 22);
        Widgets.style(name); Widgets.style(mail);
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 4));
        p.add(new JLabel("Full name *")); p.add(name); p.add(new JLabel("Email")); p.add(mail);
        p.add(new JLabel("Username: " + u.getUsername() + "   Role: " + u.getRole() + " (fixed)"));
        if (JOptionPane.showConfirmDialog(this, p, "Edit member", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try { ctx.admin().updateUser(u, name.getText(), mail.getText(), ctx.user()); ctx.refreshAll(); } catch (RuntimeException ex) { UiUtil.showError(this, ex); }
    }

    private void toggle() {
        User u = selected();
        if (u == null) return;
        try { ctx.admin().setActive(u, !u.isActive(), ctx.user()); ctx.refreshAll(); } catch (RuntimeException ex) { UiUtil.showError(this, ex); }
    }

    private void reset() {
        User u = selected();
        if (u == null) return;
        JPasswordField pw = new JPasswordField(20);
        Widgets.style(pw);
        Object[] msg = {"New password for " + u.getFullName() + " (min. 6 characters):", pw};
        if (JOptionPane.showConfirmDialog(this, msg, "Reset password", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try { ctx.admin().resetPassword(u, new String(pw.getPassword()), ctx.user()); } catch (RuntimeException ex) { UiUtil.showError(this, ex); }
    }

    @Override public void refresh() {
        rows.clear();
        rows.addAll(ctx.db().getUsers());
        model.fireTableDataChanged();
    }
}
