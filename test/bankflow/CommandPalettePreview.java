package bankflow;

import bankflow.ui.CommandPalette;
import javax.swing.*;
import java.util.List;

/** Test helper: builds the command palette content without opening a dialog. */
public class CommandPalettePreview {
    public static JComponent make(AppContext ctx) {
        return CommandPalette.preview(ctx, List.of(
                new CommandPalette.Command("New task", "Ctrl+N", "Action", () -> { }),
                new CommandPalette.Command("Go to Dashboard", "Overview", "Go to", () -> { }),
                new CommandPalette.Command("Go to Kanban Board", "Today's board", "Go to", () -> { }),
                new CommandPalette.Command("Switch to dark theme", "Ctrl+Shift+D", "Action", () -> { })), "ka");
    }
}
