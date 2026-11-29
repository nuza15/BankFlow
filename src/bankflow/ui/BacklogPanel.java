package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.*;

/** The Backlog: a sortable table of all tasks. Double-click opens a task, right-click opens a menu. */
public class BacklogPanel extends JPanel implements Refreshable {
    private static final String[] COLUMNS = {"ID", "Title", "Type", "Priority", "Project", "Assigned to", "Next date", "Status", "Repeats"};

    private final AppContext ctx;
    private final FilterBar filterBar;
    private final List<Task> rows = new ArrayList<>();
    private final JLabel count = new JLabel();
    private final JPanel headerHolder = new JPanel(new BorderLayout());
    private final AbstractTableModel model = new AbstractTableModel() {
        public int getRowCount() { return rows.size(); }
        public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int c) { return COLUMNS[c]; }
        @Override public Class<?> getColumnClass(int c) {
            return switch (c) { case 0 -> Integer.class; case 3 -> Priority.class; case 6 -> LocalDate.class; default -> String.class; };
        }
        public Object getValueAt(int r, int c) {
            Task t = rows.get(r);
            LocalDate today = LocalDate.now();
            return switch (c) {
                case 0 -> t.getId();
                case 1 -> t.getTitle();
                case 2 -> String.valueOf(t.getType());
                case 3 -> t.getPriority();
                case 4 -> t.getProject() == null ? "" : t.getProject().getName();
                case 5 -> String.join(", ", t.getAssignees().stream().map(User::getFullName).toList());
                case 6 -> t.getNextDate(today);
                case 7 -> t.getStatusOn(today, ctx.db().todo()).getName();
                default -> t instanceof RecurringTask rt ? rt.getRule().toString() : "";
            };
        }
    };
    private final JTable table = new JTable(model);

    public BacklogPanel(AppContext ctx, FilterBar filterBar) {
        this.ctx = ctx;
        this.filterBar = filterBar;
        setLayout(new BorderLayout(0, 0));
        setOpaque(false);
        setBorder(new EmptyBorder(18, 22, 14, 22));
        headerHolder.setOpaque(false);
        add(headerHolder, BorderLayout.NORTH);

        Theme.styleTable(table);
        table.setAutoCreateRowSorter(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setMaxWidth(56);
        table.getColumnModel().getColumn(1).setPreferredWidth(250);
        table.getColumnModel().getColumn(2).setPreferredWidth(140);
        table.getColumnModel().getColumn(3).setPreferredWidth(90);
        table.getColumnModel().getColumn(4).setPreferredWidth(150);
        table.getColumnModel().getColumn(5).setPreferredWidth(210);
        table.getColumnModel().getColumn(6).setPreferredWidth(120);
        table.getColumnModel().getColumn(6).setMinWidth(110);
        table.getColumnModel().getColumn(7).setPreferredWidth(120);
        table.getColumnModel().getColumn(3).setMinWidth(90);
        table.getColumnModel().getColumn(8).setPreferredWidth(110);
        table.getColumnModel().getColumn(8).setMinWidth(100);
        table.getColumnModel().getColumn(3).setCellRenderer((t, v, sel, foc, r, c) -> pillCell(sel, r, v instanceof Priority p ? Widgets.Pill.priority(p) : null));
        table.getColumnModel().getColumn(7).setCellRenderer((t, v, sel, foc, r, c) -> {
            String name = String.valueOf(v);
            Status s = ctx.db().getStatuses().stream().filter(x -> x.getName().equals(name)).findFirst().orElse(null);
            return pillCell(sel, r, Widgets.Pill.colored(name, Theme.statusColor(ctx.db(), s)));
        });
        table.getColumnModel().getColumn(6).setCellRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                super.getTableCellRendererComponent(t, v instanceof LocalDate d ? d.format(UiUtil.DATE) : "", sel, false, r, c);
                setBorder(new EmptyBorder(0, 12, 0, 12));
                setForeground(v instanceof LocalDate d && d.isBefore(LocalDate.now()) ? Theme.DANGER : Theme.TEXT);
                setBackground(Theme.rowBackground(sel, r));
                return this;
            }
        });
        UiUtil.onDoubleClick(table, () -> { Task t = selected(); if (t != null) TaskActions.open(ctx, t, LocalDate.now()); });
        table.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { select(e); }
            @Override public void mouseReleased(MouseEvent e) { select(e); }
            private void select(MouseEvent e) {
                if (!e.isPopupTrigger()) return;
                int r = table.rowAtPoint(e.getPoint());
                if (r < 0) return;
                table.setRowSelectionInterval(r, r);
                Task t = selected();
                if (t != null) TaskActions.popup(ctx, BacklogPanel.this, t, LocalDate.now()).show(table, e.getX(), e.getY());
            }
        });
        table.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "open");
        table.getActionMap().put("open", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { Task t = selected(); if (t != null) TaskActions.open(ctx, t, LocalDate.now()); }
        });
        table.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "delete");
        table.getActionMap().put("delete", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { Task t = selected(); if (t != null) TaskActions.delete(ctx, BacklogPanel.this, t); }
        });
        add(Widgets.tableCard(table), BorderLayout.CENTER);
        count.setForeground(Theme.MUTED);
        count.setFont(Theme.font(Font.PLAIN, 12f));
        count.setBorder(new EmptyBorder(8, 4, 0, 0));
        add(count, BorderLayout.SOUTH);
        refresh();
    }

    private Component pillCell(boolean sel, int row, JComponent pill) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        p.setBackground(Theme.rowBackground(sel, row));
        p.setOpaque(true);
        if (pill != null) {
            JPanel inner = new JPanel(new GridBagLayout());
            inner.setOpaque(false);
            inner.add(pill);
            p.setLayout(new GridBagLayout());
            GridBagConstraints c = new GridBagConstraints();
            c.insets = new Insets(0, 12, 0, 0);
            c.anchor = GridBagConstraints.WEST;
            p.add(pill, c);
        }
        return p;
    }

    private Task selected() {
        int r = table.getSelectedRow();
        return r < 0 ? null : rows.get(table.convertRowIndexToModel(r));
    }

    @Override public void refresh() {
        int keep = -1;
        Task sel = selected();
        if (sel != null) keep = sel.getId();
        rows.clear();
        rows.addAll(ctx.tasks().search(filterBar.getFilter()));
        model.fireTableDataChanged();
        for (int i = 0; i < rows.size(); i++)
            if (rows.get(i).getId() == keep) { int v = table.convertRowIndexToView(i); table.setRowSelectionInterval(v, v); }
        int total = ctx.db().getTasks().size();
        headerHolder.removeAll();
        Widgets.AppButton add = new Widgets.AppButton("+ New Task").primary();
        add.addActionListener(e -> TaskActions.open(ctx, null, LocalDate.now()));
        headerHolder.add(Widgets.header("Backlog", rows.size() + " of " + total + " tasks across the team", Widgets.buttonRow(add)), BorderLayout.CENTER);
        headerHolder.revalidate(); headerHolder.repaint();
        count.setText("Double-click to open  \u00B7  Enter to edit  \u00B7  Delete to remove  \u00B7  right-click for more  \u00B7  click a column header to sort");
    }
}
