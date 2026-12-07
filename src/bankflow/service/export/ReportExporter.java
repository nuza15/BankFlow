package bankflow.service.export;

import java.io.IOException;
import java.io.Writer;
import java.util.List;

/** Strategy: one way of writing the task list (CSV, JSON, Markdown...). */
public interface ReportExporter {
    String name();
    String extension();
    void write(List<TaskRow> rows, Writer out) throws IOException;
}
