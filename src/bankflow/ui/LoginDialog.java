package bankflow.ui;

import bankflow.AppContext;
import bankflow.model.TeamMember;
import java.awt.Frame;
import java.awt.event.KeyEvent;
import javax.swing.*;

/** Modal window that hosts the {@link LoginPanel}. */
public class LoginDialog extends JDialog {
    private TeamMember result;

    private LoginDialog(AppContext ctx) {
        super((Frame) null, "BankFlow", true);
        setIconImage(UiUtil.appIcon());
        LoginPanel panel = new LoginPanel(ctx, user -> { result = user; dispose(); }, () -> { result = null; dispose(); });
        getContentPane().add(panel);
        getRootPane().setDefaultButton(panel.getDefaultButton());
        getRootPane().registerKeyboardAction(e -> { result = null; dispose(); }, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(780, 470);
        setResizable(false);
        setLocationRelativeTo(null);
    }

    /** Shows the dialog; returns the logged-in user, or null if the user quit. */
    public static TeamMember show(AppContext ctx) {
        LoginDialog d = new LoginDialog(ctx);
        d.setVisible(true);
        return d.result;
    }
}
