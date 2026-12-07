package bankflow.service.export;

import java.io.IOException;
import java.io.Writer;
import java.util.List;

public final class JsonExporter implements ReportExporter {
    @Override public String name() { return "JSON"; }
    @Override public String extension() { return "json"; }

    @Override public void write(List<TaskRow> rows, Writer out) throws IOException {
        out.write("[\n");
        for (int i = 0; i < rows.size(); i++) {
            TaskRow r = rows.get(i);
            out.write("  {" + field("id", r.id()) + ", " + field("title", r.title()) + ", " + field("type", r.type()) + ", " + field("project", r.project())
                    + ", " + field("priority", r.priority()) + ", " + field("status", r.status()) + ", " + field("assignedTo", r.assignees())
                    + ", " + field("nextDate", r.nextDate()) + ", " + field("repeats", r.repeats()) + ", " + field("minutes", r.minutes()) + "}"
                    + (i < rows.size() - 1 ? "," : "") + "\n");
        }
        out.write("]\n");
    }

    private static String field(String k, int v) { return "\"" + k + "\": " + v; }
    private static String field(String k, String v) { return "\"" + k + "\": \"" + esc(v) + "\""; }

    private static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : (s == null ? "" : s).toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> { if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c); }
            }
        }
        return b.toString();
    }
}
