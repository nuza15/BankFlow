package bankflow.service.export;

/** Checked exception for everything that can go wrong while exporting a report. */
public class ExportException extends Exception {
    public ExportException(String message, Throwable cause) { super(message, cause); }
}
