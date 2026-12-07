package bankflow.service.export;

import java.io.IOException;
import java.io.Writer;
import java.util.List;

public final class MarkdownExporter implements ReportExporter {
    @Override public String name() { return "Markdown report"; }
    @Override public String extension() { return "md"; }

    @Override public void write(List<TaskRow> rows, Writer out) throws IOException {
        out.write("# BankFlow task report\n\n" + rows.size() + " tasks\n\n");
        out.write("| ID | Title | Type | Project | Priority | Status | Assigned to | Next date |\n|---|---|---|---|---|---|---|---|\n");
        for (TaskRow r : rows)
            out.write("| " + r.id() + " | " + c(r.title()) + " | " + c(r.type()) + " | " + c(r.project()) + " | " + r.priority() + " | " + r.status()
                    + " | " + c(r.assignees()) + " | " + r.nextDate() + " |\n");
    }

    private static String c(String s) { return (s == null ? "" : s).replace("|", "\\|"); }
}
