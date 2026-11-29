package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import java.awt.*;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Administrator screen: task types and custom statuses. */
public class SettingsPanel extends JPanel implements Refreshable {
    private final AppContext ctx;
    private final DefaultListModel<TaskType> typeModel = new DefaultListModel<>();
    private final DefaultListModel<Status> statusModel = new DefaultListModel<>();
    private final JList<TaskType> typeList = new JList<>(typeModel);
    private final JList<Status> statusList = new JList<>(statusModel);

    public SettingsPanel(AppContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout());
        setOpaque(false);
        setBorder(new EmptyBorder(18, 22, 18, 22));
        add(Widgets.header("Types & Statuses", "Categories for tasks and the columns of the Kanban board", null), BorderLayout.NORTH);

        JPanel center = new JPanel(new GridLayout(1, 2, 16, 0));
        center.setOpaque(false);
        center.add(section("Task types", "Used to categorise work, e.g. KYC Review or Fraud Investigation", typeList,
                () -> ask("New task type", "Name", "", n -> ctx.admin().addType(n, ctx.user())),
                () -> { TaskType t = typeList.getSelectedValue(); if (t != null) ask("Rename task type", "Name", t.getName(), n -> ctx.admin().renameType(t, n, ctx.user())); },
                () -> { TaskType t = typeList.getSelectedValue(); if (t != null) run(() -> ctx.admin().deleteType(t, ctx.user())); }));
        center.add(section("Statuses", "To Do, In Progress and Completed are fixed; add your own, e.g. \"Waiting for Customer\"", statusList,
                () -> ask("New status", "Name", "", n -> ctx.admin().addStatus(n, ctx.user())),
                () -> { Status s = statusList.getSelectedValue(); if (s != null) ask("Rename status", "Name", s.getName(), n -> ctx.admin().renameStatus(s, n, ctx.user())); },
                () -> { Status s = statusList.getSelectedValue(); if (s != null) run(() -> ctx.admin().deleteStatus(s, ctx.user())); }));
        add(center, BorderLayout.CENTER);
        refresh();
    }

    private JPanel section(String title, String hint, JList<?> list, Runnable add, Runnable rename, Runnable delete) {
        Widgets.RoundedPanel p = new Widgets.RoundedPanel(new BorderLayout(0, 8)).pad(14, 16, 14, 16);
        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(title);
        t.setFont(Theme.font(Font.BOLD, 15f));
        JLabel h = new JLabel("<html>" + hint + "</html>");
        h.setForeground(Theme.MUTED);
        h.setFont(Theme.font(Font.PLAIN, 12f));
        head.add(t); head.add(Box.createVerticalStrut(2)); head.add(h);
        p.add(head, BorderLayout.NORTH);
        list.setFixedCellHeight(34);
        list.setSelectionBackground(Theme.ACCENT_SOFT);
        list.setSelectionForeground(Theme.TEXT);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                JLabel c = (JLabel) super.getListCellRendererComponent(l, v, i, sel, false);
                c.setBorder(new EmptyBorder(0, 10, 0, 10));
                c.setBackground(sel ? Theme.ACCENT_SOFT : Color.WHITE);
                c.setForeground(Theme.TEXT);
                if (v instanceof Status s && s.isDefaultStatus()) c.setText(s.getName() + "   (fixed)");
                return c;
            }
        });
        JScrollPane sp = new JScrollPane(list);
        Widgets.thinScroll(sp);
        sp.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        p.add(sp, BorderLayout.CENTER);
        Widgets.AppButton a = new Widgets.AppButton("+ Add").primary(), r = new Widgets.AppButton("Rename"), d = new Widgets.AppButton("Delete").danger();
        a.addActionListener(e -> add.run()); r.addActionListener(e -> rename.run()); d.addActionListener(e -> delete.run());
        JPanel b = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        b.setOpaque(false);
        b.add(a); b.add(r); b.add(d);
        p.add(b, BorderLayout.SOUTH);
        return p;
    }

    private void ask(String title, String label, String initial, Consumer<String> action) {
        String v = (String) JOptionPane.showInputDialog(this, label + ":", title, JOptionPane.PLAIN_MESSAGE, null, null, initial);
        if (v == null) return;
        run(() -> action.accept(v));
    }

    private void run(Runnable r) {
        try { r.run(); ctx.refreshAll(); } catch (RuntimeException ex) { UiUtil.showError(this, ex); }
    }

    @Override public void refresh() {
        typeModel.clear(); statusModel.clear();
        ctx.db().getTaskTypes().forEach(typeModel::addElement);
        ctx.db().getStatuses().forEach(statusModel::addElement);
    }
}
