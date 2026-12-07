package bankflow.service.export;

import java.io.IOException;
import java.io.Writer;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class CsvExporter implements ReportExporter {
    @Override public String name() { return "CSV (Excel)"; }
    @Override public String extension() { return "csv"; }

    @Override public void write(List<TaskRow> rows, Writer out) throws IOException {
        out.write('﻿');   // byte order mark so Excel reads the accents correctly
        out.write("ID,Title,Type,Project,Priority,Status,Assigned to,Next date,Repeats,Minutes\r\n");
        for (TaskRow r : rows) {
            out.write(Stream.of(String.valueOf(r.id()), r.title(), r.type(), r.project(), r.priority(), r.status(), r.assignees(), r.nextDate(), r.repeats(), String.valueOf(r.minutes()))
                    .map(CsvExporter::cell).collect(Collectors.joining(",")));
            out.write("\r\n");
        }
    }

    private static String cell(String s) {
        String v = s == null ? "" : s;
        return v.contains(",") || v.contains("\"") || v.contains("\n") ? "\"" + v.replace("\"", "\"\"") + "\"" : v;
    }
}
