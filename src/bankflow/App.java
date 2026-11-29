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
        SwingUtilities.invokeLater(App::start);
    }

    private static void start() {
        bankflow.ui.Theme.install();
        AppContext ctx = openStorage();
        int rescheduled = 0;
        try {
            rescheduled = ctx.scheduler().catchUp(LocalDate.now());
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(null, ex.getMessage(), "BankFlow", JOptionPane.WARNING_MESSAGE);
        }
        login(ctx, rescheduled);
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
        MainFrame frame = openMain(ctx, "Dashboard");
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
