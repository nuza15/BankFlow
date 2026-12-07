package bankflow.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * A Scrum sprint. Sprints are not stored: they are fixed-length time boxes that are calculated from the date
 * (every {@value #LENGTH_DAYS} days, counted from {@link #ANCHOR}), so the app needs no extra database table.
 */
public record Sprint(int number, LocalDate start, LocalDate end) {
    public static final int LENGTH_DAYS = 14;
    /** Monday on which sprint 1 started (the beginning of the semester). */
    public static final LocalDate ANCHOR = LocalDate.of(2026, 9, 7);

    public static Sprint of(LocalDate day) {
        long days = ChronoUnit.DAYS.between(ANCHOR, day);
        long index = Math.floorDiv(days, (long) LENGTH_DAYS);
        LocalDate start = ANCHOR.plusDays(index * LENGTH_DAYS);
        return new Sprint((int) index + 1, start, start.plusDays(LENGTH_DAYS - 1));
    }

    public Sprint previous() { return of(start.minusDays(1)); }
    public Sprint next() { return of(end.plusDays(1)); }
    public boolean contains(LocalDate d) { return !d.isBefore(start) && !d.isAfter(end); }
    public int length() { return LENGTH_DAYS; }
    public String label() { return "Sprint " + number; }
}
