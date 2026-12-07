package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.Project;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;

/** Administrator screen: create, edit, archive and delete projects. */
public class ProjectsPanel extends JPanel implements Refreshable {
    private final AppContext ctx;
    private final List<Project> rows = new ArrayList<>();
    private final String[] cols = {"Name", "Description", "Tasks", "Status"};
    private final AbstractTableModel model = new AbstractTableModel() {
        public int getRowCount() { return rows.size(); }
        public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }
        public Object getValueAt(int r, int c) {
            Project p = rows.get(r);
            return switch (c) { case 0 -> p.getName(); case 1 -> p.getDescription(); case 2 -> String.valueOf(ctx.admin().countTasks(p)); default -> p.isArchived() ? "Archived" : "Active"; };
        }
    };
    private final JTable table = new JTable(model);

    public ProjectsPanel(AppContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout());
        setOpaque(false);
        setBorder(new EmptyBorder(18, 22, 18, 22));
        Widgets.AppButton add = new Widgets.AppButton("+ New project").primary(), edit = new Widgets.AppButton("Edit"),
                archive = new Widgets.AppButton("Archive / Restore"), del = new Widgets.AppButton("Delete").danger();
        add.addActionListener(e -> form(null)); edit.addActionListener(e -> form(selected()));
        archive.addActionListener(e -> toggleArchive()); del.addActionListener(e -> delete());
        add(Widgets.header("Projects", "Group tasks into projects such as Loan Processing or Compliance", Widgets.buttonRow(edit, archive, del, add)), BorderLayout.NORTH);
        Theme.styleTable(table);
        table.setAutoCreateRowSorter(true);
        table.getColumnModel().getColumn(1).setPreferredWidth(380);
        table.getColumnModel().getColumn(2).setMaxWidth(80);
        UiUtil.onDoubleClick(table, () -> form(selected()));
        add(Widgets.tableCard(table), BorderLayout.CENTER);
        refresh();
    }

    private Project selected() {
        int r = table.getSelectedRow();
        return r < 0 ? null : rows.get(table.convertRowIndexToModel(r));
    }

    private void form(Project p) {
        JTextField name = new JTextField(p == null ? "" : p.getName(), 24);
        JTextField desc = new JTextField(p == null ? "" : p.getDescription(), 24);
        Widgets.style(name); Widgets.style(desc);
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 4));
        panel.add(new JLabel("Name *")); panel.add(name); panel.add(new JLabel("Description")); panel.add(desc);
        if (JOptionPane.showConfirmDialog(this, panel, p == null ? "New project" : "Edit project", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
            if (p == null) ctx.admin().createProject(name.getText(), desc.getText(), ctx.user());
            else ctx.admin().updateProject(p, name.getText(), desc.getText(), ctx.user());
            ctx.refreshAll();
        } catch (RuntimeException ex) { UiUtil.showError(this, ex); }
    }

    private void toggleArchive() {
        Project p = selected();
        if (p == null) return;
        try { ctx.admin().setArchived(p, !p.isArchived(), ctx.user()); ctx.refreshAll(); } catch (RuntimeException ex) { UiUtil.showError(this, ex); }
    }

    private void delete() {
        Project p = selected();
        if (p == null) return;
        Project replacement = null;
        int n = ctx.admin().countTasks(p);
        if (n > 0) {
            JComboBox<Project> box = new JComboBox<>();
            box.addItem(null);
            for (Project o : ctx.db().getProjects()) if (!o.equals(p)) box.addItem(o);
            box.setRenderer(new DefaultListCellRenderer() {
                @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                    return super.getListCellRendererComponent(l, v == null ? "(no project - just unlink the tasks)" : v, i, s, f);
                }
            });
            Object[] msg = {"\"" + p.getName() + "\" still has " + n + " task(s). Move them to:", box};
            if (JOptionPane.showConfirmDialog(this, msg, "Delete project", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) return;
            replacement = (Project) box.getSelectedItem();
        } else if (JOptionPane.showConfirmDialog(this, "Delete the project \"" + p.getName() + "\"?", "Delete project", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) return;
        try { ctx.admin().deleteProject(p, replacement, ctx.user()); ctx.refreshAll(); } catch (RuntimeException ex) { UiUtil.showError(this, ex); }
    }

    @Override public void refresh() {
        rows.clear();
        rows.addAll(ctx.db().getProjects());
        model.fireTableDataChanged();
    }
}
