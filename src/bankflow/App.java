package bankflow;

import bankflow.data.FileTaskRepository;
import bankflow.data.MySqlTaskRepository;
import bankflow.data.StorageConfig;
import bankflow.model.TeamMember;
import bankflow.ui.LoginDialog;
import bankflow.ui.MainFrame;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import javax.swing.*;

/** BankFlow desktop application entry point. */
public class App {
    public static void main(String[] args) {
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        System.setProperty("apple.awt.application.name", "BankFlow");
        boolean reset = java.util.Arrays.asList(args).contains("--reset");
        SwingUtilities.invokeLater(() -> start(reset));
    }

    private static void start(boolean reset) {
        bankflow.ui.Theme.install();
        if (reset) resetData();
        AppContext ctx = openStorage();
        int rescheduled = 0;
        try {
            rescheduled = ctx.scheduler().catchUp(LocalDate.now());
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(null, ex.getMessage(), "BankFlow", JOptionPane.WARNING_MESSAGE);
        }
        login(ctx, rescheduled);
    }

    /** Wipes all saved data (file or MySQL tables) so the demo accounts and tasks are created again. Run with --reset. */
    private static void resetData() {
        int ok = JOptionPane.showConfirmDialog(null, "This deletes ALL BankFlow data (users, tasks, history) and restores the demo data.\nContinue?",
                "Reset BankFlow data", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;
        try {
            StorageConfig cfg = StorageConfig.load();
            if (cfg.mysql) {
                try (java.sql.Connection c = java.sql.DriverManager.getConnection(cfg.jdbcUrl(), cfg.user, cfg.password);
                     java.sql.Statement st = c.createStatement()) {
                    java.util.List<String> tables = new java.util.ArrayList<>();
                    try (java.sql.ResultSet rs = st.executeQuery("SHOW TABLES")) { while (rs.next()) tables.add(rs.getString(1)); }
                    st.execute("SET FOREIGN_KEY_CHECKS=0");
                    for (String t : tables) st.execute("DROP TABLE IF EXISTS `" + t + "`");
                    st.execute("SET FOREIGN_KEY_CHECKS=1");
                }
            }
            Path file = System.getProperty("bankflow.data") != null ? Paths.get(System.getProperty("bankflow.data")) : FileTaskRepository.defaultFile();
            java.nio.file.Files.deleteIfExists(file);
            JOptionPane.showMessageDialog(null, "Data reset. Demo accounts: admin / admin123, emily / emily123", "BankFlow", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(null, "Reset failed: " + ex.getMessage(), "BankFlow", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Uses MySQL when bankflow.properties asks for it, otherwise a local file. */
    private static AppContext openStorage() {
        StorageConfig cfg;
        try {
            cfg = StorageConfig.load();
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(null, ex.getMessage(), "BankFlow", JOptionPane.ERROR_MESSAGE);
            cfg = null;
        }
        while (cfg != null && cfg.mysql) {
            try {
                return new AppContext(new MySqlTaskRepository(cfg));
            } catch (RuntimeException ex) {
                Object[] options = {"Retry", "Use a local file instead", "Quit"};
                int c = JOptionPane.showOptionDialog(null,
                        "BankFlow could not connect to MySQL (" + cfg.describe() + ").\n\n" + ex.getMessage()
                                + "\n\nCheck that the server is running and bankflow.properties is correct.",
                        "Database connection", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null, options, options[0]);
                if (c == 1) break;
                if (c != 0) System.exit(0);
            }
        }
        Path file = System.getProperty("bankflow.data") != null ? Paths.get(System.getProperty("bankflow.data")) : FileTaskRepository.defaultFile();
        try {
            return new AppContext(new FileTaskRepository(file));
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(null, "BankFlow could not open its data file:\n" + ex.getMessage(), "BankFlow", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
            return null;
        }
    }

    private static void login(AppContext ctx, int rescheduled) {
        TeamMember user = LoginDialog.show(ctx);
        if (user == null) System.exit(0);
        ctx.setUser(user);
        MainFrame frame = openMain(ctx, user.isAdmin() ? "Dashboard" : "My Tasks");   // members start on their own list
        if (rescheduled > 0)
            JOptionPane.showMessageDialog(frame, rescheduled + " unfinished task(s) from earlier days were moved forward and their priority was raised.",
                    "End-of-day rescheduling", JOptionPane.INFORMATION_MESSAGE);
    }

    /** Opens the main window; also used to rebuild it after the theme was switched. */
    private static MainFrame openMain(AppContext ctx, String startCard) {
        MainFrame frame = new MainFrame(ctx, () -> login(ctx, 0), card -> openMain(ctx, card), startCard);
        frame.setVisible(true);
        return frame;
    }

}
