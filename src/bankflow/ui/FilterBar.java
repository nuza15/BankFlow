package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import bankflow.service.TaskFilter;
import java.awt.*;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Search box and filters shared by the Backlog, Kanban board and Calendar. */
public class FilterBar extends JPanel {
    private final AppContext ctx;
    private final Widgets.SearchField search = new Widgets.SearchField(16, "Search tasks...  (Ctrl+F)");
    private final Widgets.AppToggle mine = new Widgets.AppToggle("My tasks", false);
    private final Widgets.AppToggle showDone = new Widgets.AppToggle("Show completed", false);
    private final JComboBox<Object> assignee = new JComboBox<>();
    private final JComboBox<Object> project = new JComboBox<>();
    private final JComboBox<Object> priority = new JComboBox<>();
    private final JComboBox<Object> type = new JComboBox<>();
    private boolean adjusting;
    private Runnable onChange = () -> { };

    public FilterBar(AppContext ctx) {
        this.ctx = ctx;
        setLayout(new FlowLayout(FlowLayout.LEFT, 8, 10));
        setBackground(Theme.CARD);
        setBorder(new MatteBorder(0, 0, 1, 0, Theme.BORDER));
        search.setToolTipText("Search in title, description, project, type and assignees");
        showDone.setToolTipText("Finished tasks are hidden. Turn this on to see them again.");
        add(search); add(mine); add(showDone);
        for (JComboBox<Object> c : java.util.List.of(assignee, project, priority, type)) {
            Widgets.styleCombo(c);
            c.setPreferredSize(new Dimension(c == assignee ? 168 : 146, 34));
            add(c);
        }
        Widgets.AppButton clear = new Widgets.AppButton("Clear").ghost();
        clear.addActionListener(e -> clear());
        add(clear);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { fire(); }
            public void removeUpdate(DocumentEvent e) { fire(); }
            public void changedUpdate(DocumentEvent e) { fire(); }
        });
        mine.addActionListener(e -> fire());
        showDone.addActionListener(e -> fire());
        for (JComboBox<Object> c : java.util.List.of(assignee, project, priority, type)) c.addActionListener(e -> fire());
        reload();
    }

    public void setOnChange(Runnable r) { this.onChange = r; }
    public void focusSearch() { search.requestFocusInWindow(); search.selectAll(); }

    private void fire() { if (!adjusting) onChange.run(); }

    private void clear() {
        adjusting = true;
        search.setText(""); mine.setSelected(false); showDone.setSelected(false);
        for (JComboBox<Object> c : java.util.List.of(assignee, project, priority, type)) c.setSelectedIndex(0);
        adjusting = false;
        onChange.run();
    }

    /** Re-reads members, projects and types (they can change in the admin screens). */
    public void reload() {
        adjusting = true;
        fill(assignee, ctx.db().getUsers().stream().filter(u -> u.isActive()).toList(), "All members");
        fill(project, ctx.db().getProjects(), "All projects");
        fill(priority, java.util.List.of(Priority.values()), "All priorities");
        fill(type, ctx.db().getTaskTypes(), "All types");
        adjusting = false;
    }

    private void fill(JComboBox<Object> box, java.util.List<?> items, String allLabel) {
        Object sel = box.getSelectedItem();
        box.removeAllItems();
        box.addItem(allLabel);
        for (Object o : items) box.addItem(o);
        box.setSelectedItem(sel != null && items.contains(sel) ? sel : allLabel);
    }

    private static <T> T pick(JComboBox<Object> box, Class<T> cls) {
        Object o = box.getSelectedItem();
        return cls.isInstance(o) ? cls.cast(o) : null;
    }

    public TaskFilter getFilter() {
        TaskFilter f = new TaskFilter();
        f.setKeyword(search.getText());
        f.setOnlyMine(mine.isSelected());
        f.setCurrentUser(ctx.user());
        f.setHideCompleted(!showDone.isSelected());
        f.setAssignee(pick(assignee, TeamMember.class));
        f.setProject(pick(project, Project.class));
        f.setPriority(pick(priority, Priority.class));
        f.setType(pick(type, TaskType.class));
        return f;
    }
}
