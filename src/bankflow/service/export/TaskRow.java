package bankflow.service.export;

/** An immutable copy of one task, taken on the UI thread so the background export never touches live objects. */
public record TaskRow(int id, String title, String type, String project, String priority, String status,
                      String assignees, String nextDate, String repeats, int minutes) { }
