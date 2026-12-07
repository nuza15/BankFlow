package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.Task;
import bankflow.service.TaskFilter;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Ctrl+K: type to jump to a screen, run an action or open a task. */
public final class CommandPalette {
    public record Command(String title, String hint, String group, Runnable run) { }

    private record Entry(String title, String hint, String group, Runnable run) { }

    private CommandPalette() { }

    public static void show(Window owner, AppContext ctx, List<Command> commands) {
        JDialog d = new JDialog(owner);
        d.setUndecorated(true);
        d.setModalityType(Dialog.ModalityType.MODELESS);
        d.setBackground(new Color(0, 0, 0, 0));
        JComponent content = createContent(ctx, commands, d::dispose, null);
        d.setContentPane((Container) content);
        d.pack();
        d.setSize(580, content.getPreferredSize().height);
        d.setLocation(owner.getX() + (owner.getWidth() - d.getWidth()) / 2, owner.getY() + 110);
        d.addWindowFocusListener(new WindowAdapter() { @Override public void windowLostFocus(WindowEvent e) { d.dispose(); } });
        d.setVisible(true);
        content.requestFocusInWindow();
        SwingUtilities.invokeLater(() -> { Component f = findField((Container) content); if (f != null) f.requestFocusInWindow(); });
    }

    /** For tests: the palette content with a query already typed in. */
    public static JComponent preview(AppContext ctx, List<Command> commands, String query) { return createContent(ctx, commands, () -> { }, query); }

    private static Component findField(Container c) {
        for (Component x : c.getComponents()) {
            if (x instanceof Widgets.SearchField) return x;
            if (x instanceof Container cc) { Component r = findField(cc); if (r != null) return r; }
        }
        return null;
    }

    /** Builds the palette (search field + result list). {@code initialQuery} is only used by tests. */
    static JComponent createContent(AppContext ctx, List<Command> commands, Runnable close, String initialQuery) {
        DefaultListModel<Entry> model = new DefaultListModel<>();
        JList<Entry> list = new JList<>(model);
        list.setOpaque(false);
        list.setFixedCellHeight(46);
        list.setCellRenderer(new ListCellRenderer<>() {
            @Override public Component getListCellRendererComponent(JList<? extends Entry> l, Entry e, int i, boolean sel, boolean foc) {
                JPanel row = new JPanel(new BorderLayout(12, 0)) {
                    @Override protected void paintComponent(Graphics g) {
                        if (sel) {
                            Graphics2D g2 = (Graphics2D) g.create();
                            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                            g2.setColor(Theme.ACCENT_SOFT);
                            g2.fillRoundRect(0, 2, getWidth(), getHeight() - 4, 12, 12);
                            g2.setColor(Theme.ACCENT);
                            g2.fillRoundRect(0, 10, 3, getHeight() - 20, 3, 3);
                            g2.dispose();
                        }
                    }
                };
                row.setOpaque(false);
                row.setBorder(new EmptyBorder(4, 14, 4, 14));
                JLabel group = new JLabel(e.group().toUpperCase());
                group.setFont(Theme.font(Font.BOLD, 9.5f));
                group.setForeground(sel ? Theme.ACCENT : Theme.FAINT);
                group.setPreferredSize(new Dimension(70, 16));
                JLabel title = new JLabel(e.title());
                title.setFont(Theme.font(sel ? Font.BOLD : Font.PLAIN, 13.5f));
                title.setForeground(Theme.TEXT);
                JLabel hint = new JLabel(e.hint());
                hint.setFont(Theme.font(Font.PLAIN, 11.5f));
                hint.setForeground(Theme.MUTED);
                row.add(group, BorderLayout.WEST); row.add(title, BorderLayout.CENTER); row.add(hint, BorderLayout.EAST);
                return row;
            }
        });

        Widgets.SearchField field = new Widgets.SearchField(28, "Type a command or a task name...");
        field.setFont(Theme.font(Font.PLAIN, 15f));
        field.setBorder(new EmptyBorder(12, 14, 12, 14));

        Runnable refill = () -> {
            String q = field.getText().trim().toLowerCase();
            List<Entry> out = new ArrayList<>();
            for (Command c : commands)
                if (q.isEmpty() || (c.title() + " " + c.hint() + " " + c.group()).toLowerCase().contains(q))
                    out.add(new Entry(c.title(), c.hint(), c.group(), c.run()));
            if (!q.isEmpty()) {
                TaskFilter f = new TaskFilter();
                f.setKeyword(q);
                int n = 0;
                for (Task t : ctx.tasks().search(f)) {
                    if (n++ >= 6) break;
                    LocalDate day = t.getNextDate(LocalDate.now());
                    out.add(new Entry(t.getTitle(), t.getPriority() + (t.getProject() == null ? "" : "  ·  " + t.getProject().getName()), "Task",
                            () -> TaskActions.open(ctx, t, day == null ? LocalDate.now() : day)));
                }
            }
            model.clear();
            out.stream().limit(9).forEach(model::addElement);
            if (!model.isEmpty()) list.setSelectedIndex(0);
        };
        field.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refill.run(); }
            public void removeUpdate(DocumentEvent e) { refill.run(); }
            public void changedUpdate(DocumentEvent e) { refill.run(); }
        });

        Runnable run = () -> {
            Entry e = list.getSelectedValue();
            if (e == null) return;
            close.run();
            SwingUtilities.invokeLater(e.run());
        };
        InputMap im = field.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap am = field.getActionMap();
        im.put(KeyStroke.getKeyStroke("DOWN"), "down"); im.put(KeyStroke.getKeyStroke("UP"), "up");
        im.put(KeyStroke.getKeyStroke("ENTER"), "go"); im.put(KeyStroke.getKeyStroke("ESCAPE"), "close");
        am.put("down", new AbstractAction() { public void actionPerformed(ActionEvent e) { move(list, 1); } });
        am.put("up", new AbstractAction() { public void actionPerformed(ActionEvent e) { move(list, -1); } });
        am.put("go", new AbstractAction() { public void actionPerformed(ActionEvent e) { run.run(); } });
        am.put("close", new AbstractAction() { public void actionPerformed(ActionEvent e) { close.run(); } });
        list.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { if (list.locationToIndex(e.getPoint()) >= 0) run.run(); }
        });
        list.addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) { int i = list.locationToIndex(e.getPoint()); if (i >= 0) list.setSelectedIndex(i); }
        });

        Widgets.RoundedPanel panel = new Widgets.RoundedPanel(new BorderLayout()).arc(18).pad(8, 8, 8, 8);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(new javax.swing.border.MatteBorder(0, 0, 1, 0, Theme.BORDER));
        field.setOpaque(false);
        top.add(field, BorderLayout.CENTER);
        JLabel esc = new JLabel("esc");
        esc.setFont(Theme.font(Font.BOLD, 10.5f));
        esc.setForeground(Theme.FAINT);
        esc.setBorder(new EmptyBorder(0, 0, 0, 12));
        top.add(esc, BorderLayout.EAST);
        panel.add(top, BorderLayout.NORTH);
        JPanel listWrap = new JPanel(new BorderLayout());
        listWrap.setOpaque(false);
        listWrap.setBorder(new EmptyBorder(6, 2, 2, 2));
        listWrap.add(list, BorderLayout.CENTER);
        panel.add(listWrap, BorderLayout.CENTER);
        JPanel shell = new JPanel(new BorderLayout());
        shell.setOpaque(false);
        shell.add(panel);
        if (initialQuery != null) field.setText(initialQuery);
        refill.run();
        int rows = Math.min(9, Math.max(1, model.size()));
        shell.setPreferredSize(new Dimension(580, 84 + rows * 46 + 14));
        return shell;
    }

    private static void move(JList<Entry> list, int delta) {
        int n = list.getModel().getSize();
        if (n == 0) return;
        int i = Math.floorMod(list.getSelectedIndex() + delta, n);
        list.setSelectedIndex(i);
        list.ensureIndexIsVisible(i);
    }
}
