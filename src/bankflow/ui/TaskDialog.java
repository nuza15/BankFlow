package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.*;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

/** Modal form to create or edit a task, with Subtasks, Notes and History tabs. */
public class TaskDialog extends JDialog {
    private final AppContext ctx;
    private final Task task;
    private final boolean readOnly;

    private final JTextField title = new JTextField(30);
    private final JTextArea description = new JTextArea(3, 30);
    private final JComboBox<TaskType> type = new JComboBox<>();
    private final JComboBox<Priority> priority = new JComboBox<>(Priority.values());
    private final JSpinner minutes = new JSpinner(new SpinnerNumberModel(30, 5, 10000, 5));
    private final JComboBox<Project> project = new JComboBox<>();
    private final JComboBox<Status> status = new JComboBox<>();
    private final DefaultListModel<LocalDate> datesModel = new DefaultListModel<>();
    private final JList<LocalDate> datesList = new JList<>(datesModel);
    private final JSpinner dateSpinner = new JSpinner(new SpinnerDateModel());
    private final JCheckBox recurring = new JCheckBox("Recurring task (the first date is the start of the series)");
    private final JComboBox<Frequency> frequency = new JComboBox<>(Frequency.values());
    private final JSpinner interval = new JSpinner(new SpinnerNumberModel(1, 1, 365, 1));
    private final DefaultListModel<TeamMember> memberModel = new DefaultListModel<>();
    private final JList<TeamMember> members = new JList<>(memberModel);
    private final DefaultListModel<Subtask> subModel = new DefaultListModel<>();
    private final JList<Subtask> subList = new JList<>(subModel);
    private final JTextArea notesView = new JTextArea();
    private final List<String> pendingNotes = new ArrayList<>();

    public static void show(AppContext ctx, Task task, LocalDate preset) {
        TaskDialog d = new TaskDialog(ctx, task, preset);
        d.setVisible(true);
    }

    private TaskDialog(AppContext ctx, Task task, LocalDate preset) {
        super(ctx.frame(), task == null ? "New Task" : "Task #" + task.getId(), java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        this.ctx = ctx;
        this.task = task;
        this.readOnly = task != null && !ctx.user().canManage(task);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Details", buildDetails());
        tabs.addTab("Subtasks", buildSubtasks());
        tabs.addTab("Notes", buildNotes());
        if (task != null) tabs.addTab("History", buildHistory());

        JButton save = new Widgets.AppButton("Save").primary();
        JButton cancel = new Widgets.AppButton(readOnly ? "Close" : "Cancel");
        save.addActionListener(e -> save());
        cancel.addActionListener(e -> dispose());
        save.setVisible(!readOnly);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        if (readOnly) buttons.add(new JLabel("Read-only: you are not assigned to this task.  "));
        buttons.add(save); buttons.add(cancel);

        getContentPane().setBackground(Color.WHITE);
        JPanel head = new JPanel(new BorderLayout());
        head.setBackground(Color.WHITE);
        head.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), BorderFactory.createEmptyBorder(14, 18, 12, 18)));
        JLabel ht = new JLabel(task == null ? "New task" : task.getTitle());
        ht.setFont(Theme.font(Font.BOLD, 18f));
        JLabel hs = new JLabel(task == null ? "Fill in the details, then save" : "Task #" + task.getId() + (readOnly ? "  \u00B7  read-only" : "  \u00B7  edit and save"));
        hs.setForeground(Theme.MUTED);
        JPanel hl = new JPanel(new GridLayout(0, 1));
        hl.setOpaque(false);
        hl.add(ht); hl.add(hs);
        head.add(hl, BorderLayout.WEST);
        getContentPane().add(head, BorderLayout.NORTH);
        getContentPane().add(tabs, BorderLayout.CENTER);
        getContentPane().add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(readOnly ? cancel : save);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        load(preset);
        pack();
        setMinimumSize(new Dimension(620, 520));
        setLocationRelativeTo(ctx.frame());
        if (readOnly) setReadOnlyFields();
    }

    // ------------------------------------------------------------------ tabs
    private JPanel buildDetails() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 12));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.NORTHWEST;
        int row = 0;

        description.setLineWrap(true); description.setWrapStyleWord(true);
        Widgets.style(title);
        description.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        for (JComboBox<?> cb : new JComboBox<?>[]{type, priority, project, status, frequency}) Widgets.styleCombo(cb);
        row = addRow(p, c, row, "Title *", title, 1, false);
        row = addRow(p, c, row, "Description", framed(new JScrollPane(description)), 1, false);
        JPanel typePrio = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        typePrio.add(type); typePrio.add(new JLabel("Priority")); typePrio.add(priority);
        typePrio.add(new JLabel("Estimate (min)")); typePrio.add(minutes);
        row = addRow(p, c, row, "Type *", typePrio, 1, false);
        JPanel projStatus = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        projStatus.add(project); projStatus.add(new JLabel("Status")); projStatus.add(status);
        row = addRow(p, c, row, "Project", projStatus, 1, false);

        JPanel dates = new JPanel(new BorderLayout(6, 0));
        datesList.setVisibleRowCount(3);
        dates.add(framed(new JScrollPane(datesList)), BorderLayout.CENTER);
        dateSpinner.setEditor(new JSpinner.DateEditor(dateSpinner, "dd/MM/yyyy"));
        JPanel dateBtns = new JPanel(new GridLayout(3, 1, 0, 3));
        JButton add = new Widgets.AppButton("Add date"), remove = new Widgets.AppButton("Remove");
        dateBtns.add(dateSpinner); dateBtns.add(add); dateBtns.add(remove);
        add.addActionListener(e -> {
            LocalDate d = ((Date) dateSpinner.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            if (!datesModel.contains(d)) {
                int i = 0;
                while (i < datesModel.size() && datesModel.get(i).isBefore(d)) i++;
                datesModel.add(i, d);
            }
        });
        remove.addActionListener(e -> { int i = datesList.getSelectedIndex(); if (i >= 0) datesModel.remove(i); });
        dates.add(dateBtns, BorderLayout.EAST);
        row = addRow(p, c, row, "Execution date(s) *", dates, 1, false);

        JPanel rec = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        rec.add(recurring); rec.add(new JLabel("Every")); rec.add(interval); rec.add(frequency);
        recurring.addActionListener(e -> updateRecurrenceEnabled());
        row = addRow(p, c, row, "Repeat", rec, 1, false);

        members.setVisibleRowCount(4);
        members.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        row = addRow(p, c, row, "Assigned to", framed(new JScrollPane(members)), 1, true);
        return p;
    }

    private static JScrollPane framed(JScrollPane sp) {
        Widgets.thinScroll(sp);
        sp.setBorder(new Widgets.RoundBorder(Theme.FIELD, 10));
        sp.getViewport().setBackground(Color.WHITE);
        return sp;
    }

    private int addRow(JPanel p, GridBagConstraints c, int row, String label, JComponent field, int span, boolean grow) {
        c.gridx = 0; c.gridy = row; c.weightx = 0; c.weighty = 0; c.fill = GridBagConstraints.NONE;
        p.add(new JLabel(label), c);
        c.gridx = 1; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
        if (grow) { c.weighty = 1; c.fill = GridBagConstraints.BOTH; }
        p.add(field, c);
        return row + 1;
    }

    private JPanel buildSubtasks() {
        JPanel p = new JPanel(new BorderLayout(6, 6));
        p.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        subList.setCellRenderer((list, value, index, sel, focus) -> {
            JCheckBox cb = new JCheckBox(value.getTitle(), value.isCompleted());
            cb.setOpaque(true);
            cb.setBackground(sel ? list.getSelectionBackground() : list.getBackground());
            return cb;
        });
        subList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int i = subList.locationToIndex(e.getPoint());
                if (!readOnly && i >= 0 && e.getX() < 26) {
                    Subtask s = subModel.get(i);
                    s.setCompleted(!s.isCompleted());
                    subList.repaint();
                }
            }
        });
        p.add(framed(new JScrollPane(subList)), BorderLayout.CENTER);
        JTextField newSub = new JTextField();
        Widgets.style(newSub);
        JButton add = new Widgets.AppButton("Add subtask"), remove = new Widgets.AppButton("Remove selected");
        Runnable doAdd = () -> {
            String t = newSub.getText().trim();
            if (!t.isEmpty()) { subModel.addElement(new Subtask(0, t)); newSub.setText(""); }
        };
        add.addActionListener(e -> doAdd.run());
        newSub.addActionListener(e -> doAdd.run());
        remove.addActionListener(e -> { int i = subList.getSelectedIndex(); if (i >= 0) subModel.remove(i); });
        JPanel bottom = new JPanel(new BorderLayout(6, 0));
        bottom.add(newSub, BorderLayout.CENTER);
        JPanel b = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        b.add(add); b.add(remove);
        bottom.add(b, BorderLayout.EAST);
        if (readOnly) { newSub.setEnabled(false); add.setEnabled(false); remove.setEnabled(false); }
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private JPanel buildNotes() {
        JPanel p = new JPanel(new BorderLayout(6, 6));
        p.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        notesView.setEditable(false); notesView.setLineWrap(true); notesView.setWrapStyleWord(true);
        notesView.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        p.add(framed(new JScrollPane(notesView)), BorderLayout.CENTER);
        JTextField newNote = new JTextField();
        Widgets.style(newNote);
        JButton add = new Widgets.AppButton("Add note");
        Runnable doAdd = () -> {
            String t = newNote.getText().trim();
            if (t.isEmpty()) return;
            if (task != null) {
                try { ctx.tasks().addNote(task, t, ctx.user()); } catch (RuntimeException ex) { UiUtil.showError(this, ex); return; }
            } else pendingNotes.add(t);
            newNote.setText("");
            renderNotes();
        };
        add.addActionListener(e -> doAdd.run());
        newNote.addActionListener(e -> doAdd.run());
        JPanel bottom = new JPanel(new BorderLayout(6, 0));
        bottom.add(newNote, BorderLayout.CENTER); bottom.add(add, BorderLayout.EAST);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private JPanel buildHistory() {
        DefaultTableModel m = new DefaultTableModel(new Object[]{"When", "Who", "Action", "From", "To"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (HistoryEntry h : ctx.tasks().historyOf(task))
            m.addRow(new Object[]{h.getTimestamp().format(UiUtil.DATE_TIME), h.getUserName(), h.getAction(), h.getOldValue(), h.getNewValue()});
        JTable t = new JTable(m);
        Theme.styleTable(t);
        t.setAutoCreateRowSorter(true);
        t.getColumnModel().getColumn(0).setPreferredWidth(120);
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        p.add(framed(new JScrollPane(t)), BorderLayout.CENTER);
        return p;
    }

    // ------------------------------------------------------------------ load / save
    private void load(LocalDate preset) {
        for (TaskType t : ctx.db().getTaskTypes()) type.addItem(t);
        project.addItem(null);
        for (Project p : ctx.db().getProjects()) if (!p.isArchived() || (task != null && p.equals(task.getProject()))) project.addItem(p);
        project.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                return super.getListCellRendererComponent(l, v == null ? "(none)" : v, i, s, f);
            }
        });
        for (Status s : ctx.db().getStatuses()) status.addItem(s);
        for (User u : ctx.db().getUsers()) if (u instanceof TeamMember m && (u.isActive() || (task != null && task.getAssignees().contains(m)))) memberModel.addElement(m);

        if (task == null) {
            status.setSelectedItem(ctx.db().todo());
            status.setEnabled(false);
            datesModel.addElement(preset == null ? LocalDate.now() : preset);
            if (ctx.user() != null) members.setSelectedValue(ctx.user(), true);
        } else {
            title.setText(task.getTitle());
            description.setText(task.getDescription());
            type.setSelectedItem(task.getType());
            priority.setSelectedItem(task.getPriority());
            minutes.setValue(task.getEstimatedMinutes());
            project.setSelectedItem(task.getProject());
            status.setSelectedItem(task.getStatus());
            for (LocalDate d : task.getDates()) datesModel.addElement(d);
            List<Integer> idx = new ArrayList<>();
            for (int i = 0; i < memberModel.size(); i++) if (task.getAssignees().contains(memberModel.get(i))) idx.add(i);
            members.setSelectedIndices(idx.stream().mapToInt(Integer::intValue).toArray());
            for (Subtask s : task.getSubtasks()) { Subtask copy = new Subtask(s.getId(), s.getTitle()); copy.setCompleted(s.isCompleted()); subModel.addElement(copy); }
            if (task instanceof RecurringTask r) {
                recurring.setSelected(true);
                frequency.setSelectedItem(r.getRule().getFrequency());
                interval.setValue(r.getRule().getInterval());
                status.setEnabled(false);
                status.setToolTipText("Recurring tasks have one status per occurrence; change it on the board.");
            }
            recurring.setEnabled(false);
        }
        updateRecurrenceEnabled();
        renderNotes();
    }

    private void updateRecurrenceEnabled() {
        boolean on = recurring.isSelected();
        frequency.setEnabled(on && !readOnly);
        interval.setEnabled(on && !readOnly);
    }

    private void renderNotes() {
        StringBuilder sb = new StringBuilder();
        if (task != null) for (Note n : task.getNotes())
            sb.append(n.getCreatedAt().format(UiUtil.DATE_TIME)).append("  ").append(n.getAuthor().getFullName()).append('\n').append(n.getText()).append("\n\n");
        for (String n : pendingNotes) sb.append("(new)  ").append(ctx.user().getFullName()).append('\n').append(n).append("\n\n");
        if (sb.length() == 0) sb.append("No notes yet.");
        notesView.setText(sb.toString());
        notesView.setCaretPosition(notesView.getDocument().getLength());
    }

    private void setReadOnlyFields() {
        for (JComponent c : new JComponent[]{title, description, type, priority, minutes, project, status, datesList, dateSpinner, recurring, frequency, interval, members})
            c.setEnabled(false);
    }

    private void save() {
        TaskRequest r = new TaskRequest();
        r.setTitle(title.getText());
        r.setDescription(description.getText());
        r.setType((TaskType) type.getSelectedItem());
        r.setPriority((Priority) priority.getSelectedItem());
        r.setEstimatedMinutes((Integer) minutes.getValue());
        r.setProject((Project) project.getSelectedItem());
        r.setStatus((Status) status.getSelectedItem());
        List<LocalDate> dates = new ArrayList<>();
        for (int i = 0; i < datesModel.size(); i++) dates.add(datesModel.get(i));
        r.setDates(dates);
        r.setAssignees(new ArrayList<>(members.getSelectedValuesList()));
        if (recurring.isSelected()) r.setRule(new RecurrenceRule((Frequency) frequency.getSelectedItem(), (Integer) interval.getValue()));
        List<Subtask> subs = new ArrayList<>();
        for (int i = 0; i < subModel.size(); i++) subs.add(subModel.get(i));
        r.setSubtasks(subs);
        r.getNoteTexts().addAll(pendingNotes);
        try {
            if (task == null) ctx.tasks().createTask(r, ctx.user());
            else ctx.tasks().updateTask(task, r, ctx.user());
        } catch (RuntimeException ex) {
            UiUtil.showError(this, ex);
            return;
        }
        dispose();
        ctx.refreshAll();
    }
}
