package bankflow.service.export;

import bankflow.data.Database;
import bankflow.model.*;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Writes reports on a background thread so the window never freezes. The data is copied into immutable {@link TaskRow}s
 * on the calling (UI) thread first; the worker thread only ever sees that copy, so no locking is needed.
 */
public final class ExportService {
    public static final List<ReportExporter> EXPORTERS = List.of(new CsvExporter(), new JsonExporter(), new MarkdownExporter());

    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "bankflow-export");
        t.setDaemon(true);
        return t;
    });

    private ExportService() { }

    /** Copies the tasks into plain values. Call on the UI thread. */
    public static List<TaskRow> snapshot(Database db, LocalDate today) {
        return db.getTasks().stream().map(t -> new TaskRow(t.getId(), t.getTitle(), String.valueOf(t.getType()),
                t.getProject() == null ? "" : t.getProject().getName(), t.getPriority().toString(), t.getStatusOn(today, db.todo()).getName(),
                String.join(", ", t.getAssignees().stream().map(User::getFullName).toList()), String.valueOf(t.getNextDate(today)),
                t instanceof RecurringTask r ? r.getRule().toString() : "", t.getEstimatedMinutes())).toList();
    }

    /** Writes the rows to the file in the background. The future fails with an {@link ExportException} if writing is not possible. */
    public static CompletableFuture<Path> exportAsync(List<TaskRow> rows, ReportExporter exporter, Path file) {
        return CompletableFuture.supplyAsync(() -> {
            try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                exporter.write(rows, w);
                return file;
            } catch (IOException e) {
                throw new CompletionException(new ExportException("Could not write " + file.getFileName() + ": " + e.getMessage(), e));
            }
        }, POOL);
    }

    /** Writes a picture (for example a screenshot of a chart page) in the background. */
    public static CompletableFuture<Path> writePngAsync(java.awt.image.BufferedImage image, Path file) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (!javax.imageio.ImageIO.write(image, "png", file.toFile())) throw new IOException("no PNG writer available");
                return file;
            } catch (IOException e) {
                throw new CompletionException(new ExportException("Could not write " + file.getFileName() + ": " + e.getMessage(), e));
            }
        }, POOL);
    }
}
