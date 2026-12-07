package bankflow.service;

import bankflow.data.Database;
import bankflow.model.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Read-only calculations behind the Insights and Sprint screens. The generic helpers ({@code countBy}, {@code sumBy})
 * work for any element and key type; the rest turns the audit trail into time series.
 */
public final class Analytics {
    private Analytics() { }

    /** A finished piece of work: the task, the day it was planned for, and when it was ticked off. */
    public record Completion(Task task, LocalDate day, LocalDateTime at) { }

    // ------------------------------------------------------------------ generic helpers
    /** Counts the items per key. Keys keep the order in which they first appear. */
    public static <T, K> Map<K, Long> countBy(Collection<? extends T> items, Function<? super T, ? extends K> key) {
        return items.stream().collect(Collectors.groupingBy(key, LinkedHashMap::new, Collectors.counting()));
    }

    /** Adds up a number per key. */
    public static <T, K> Map<K, Integer> sumBy(Collection<? extends T> items, Function<? super T, ? extends K> key, ToIntFunction<? super T> value) {
        return items.stream().collect(Collectors.groupingBy(key, LinkedHashMap::new, Collectors.summingInt(value)));
    }

    /** The {@code n} entries with the highest values, largest first. */
    public static <K> List<Map.Entry<K, Integer>> top(Map<K, Integer> values, int n) {
        return values.entrySet().stream().sorted(Map.Entry.<K, Integer>comparingByValue().reversed()).limit(n).collect(Collectors.toList());
    }

    /** One value for every day from {@code from} to {@code to} (inclusive), 0 where nothing happened. */
    public static Map<LocalDate, Integer> perDay(Collection<LocalDateTime> moments, LocalDate from, LocalDate to) {
        Map<LocalDate, Integer> out = new LinkedHashMap<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) out.put(d, 0);
        for (LocalDateTime m : moments) out.computeIfPresent(m.toLocalDate(), (k, v) -> v + 1);
        return out;
    }

    /** Sum of the last {@code window} days for every day from {@code from} on (a trailing total smooths out single quiet days). */
    public static Map<LocalDate, Integer> rollingSum(Map<LocalDate, Integer> daily, LocalDate from, int window) {
        Map<LocalDate, Integer> out = new LinkedHashMap<>();
        for (LocalDate d : daily.keySet()) {
            if (d.isBefore(from)) continue;
            int sum = 0;
            for (int i = 0; i < window; i++) sum += daily.getOrDefault(d.minusDays(i), 0);
            out.put(d, sum);
        }
        return out;
    }

    // ------------------------------------------------------------------ audit trail -> facts
    private static final Pattern DAY = Pattern.compile("\\((\\d{4}-\\d{2}-\\d{2})\\)");

    /**
     * Every piece of work that is finished right now, with the time it was finished. The audit trail is replayed in order,
     * so a task that was completed and later re-opened (for example with Undo) is not counted.
     */
    public static List<Completion> completions(Database db) {
        Status completed = db.completed();
        Set<Task> existing = new HashSet<>(db.getTasks());
        Map<String, Completion> open = new LinkedHashMap<>();
        List<HistoryEntry> ordered = new ArrayList<>(db.getHistory());
        ordered.sort(Comparator.comparing(HistoryEntry::getTimestamp).thenComparingInt(HistoryEntry::getId));
        for (HistoryEntry h : ordered) {
            if (!"Status changed".equals(h.getAction()) || !existing.contains(h.getTask())) continue;
            Matcher m = DAY.matcher(h.getNewValue() == null ? "" : h.getNewValue());
            LocalDate day = m.find() ? LocalDate.parse(m.group(1)) : plannedDay(h.getTask(), h.getTimestamp().toLocalDate());
            String key = h.getTask().getId() + "@" + day;
            if (h.getNewValue() != null && h.getNewValue().startsWith(completed.getName())) open.put(key, new Completion(h.getTask(), day, h.getTimestamp()));
            else open.remove(key);
        }
        return new ArrayList<>(open.values());
    }

    /** The date of a one-time task that is closest to (and not after) the given day. */
    private static LocalDate plannedDay(Task t, LocalDate when) {
        LocalDate best = null;
        for (LocalDate d : t.getDates()) if (!d.isAfter(when)) best = d;
        return best != null ? best : t.getDates().isEmpty() ? when : t.getDates().get(0);
    }

    /** Moments at which tasks were created. */
    public static List<LocalDateTime> creations(Database db) {
        return db.getHistory().stream().filter(h -> "Task created".equals(h.getAction())).map(HistoryEntry::getTimestamp).collect(Collectors.toList());
    }

    /** Every logged action (used for the activity heat map). */
    public static List<LocalDateTime> activity(Database db) {
        return db.getHistory().stream().map(HistoryEntry::getTimestamp).collect(Collectors.toList());
    }

    // ------------------------------------------------------------------ sprints
    /** The one-time tasks planned inside the sprint (recurring routine work is not part of a sprint commitment). */
    public static List<Task> sprintScope(Database db, Sprint s) {
        return db.getTasks().stream().filter(t -> !t.isRecurring() && !t.getDates().isEmpty() && s.contains(t.getDates().get(0)))
                .sorted(Comparator.comparing((Task t) -> t.getDates().get(0)).thenComparing(Task::getTitle)).collect(Collectors.toList());
    }

    public static boolean isDone(Database db, Task t) { return db.completed().equals(t.getStatus()); }

    /** Estimated effort in hours. */
    public static double hours(Task t) { return t.getEstimatedMinutes() / 60.0; }

    public record BurnPoint(LocalDate day, double ideal, Double actual) { }

    /** Remaining effort at the end of each day of the sprint (actual is null for days that have not happened yet). */
    public static List<BurnPoint> burndown(Database db, Sprint s, LocalDate today) {
        List<Task> scope = sprintScope(db, s);
        double total = scope.stream().mapToDouble(Analytics::hours).sum();
        Map<Task, LocalDateTime> finished = new HashMap<>();
        for (Completion c : completions(db)) if (!c.task().isRecurring()) finished.put(c.task(), c.at());
        List<BurnPoint> out = new ArrayList<>();
        for (int i = 0; i < s.length(); i++) {
            LocalDate d = s.start().plusDays(i);
            double ideal = total * (1.0 - (i + 1) / (double) s.length());
            Double actual = null;
            if (!d.isAfter(today)) {
                double burned = 0;
                for (Task t : scope) {
                    LocalDateTime at = finished.get(t);
                    if (at != null && !at.toLocalDate().isAfter(d)) burned += hours(t);
                }
                actual = Math.max(0, total - burned);
            }
            out.add(new BurnPoint(d, Math.max(0, ideal), actual));
        }
        return out;
    }

    /** Effort (hours) finished in each of the last {@code count} sprints, oldest first. */
    public static LinkedHashMap<Sprint, Double> velocity(Database db, Sprint current, int count) {
        LinkedHashMap<Sprint, Double> out = new LinkedHashMap<>();
        List<Sprint> sprints = new ArrayList<>();
        Sprint s = current;
        for (int i = 0; i < count; i++) { sprints.add(0, s); s = s.previous(); }
        for (Sprint sp : sprints) out.put(sp, 0.0);
        for (Completion c : completions(db)) {
            if (c.task().isRecurring()) continue;
            for (Sprint sp : sprints) if (sp.contains(c.at().toLocalDate())) out.merge(sp, hours(c.task()), Double::sum);
        }
        return out;
    }
}
