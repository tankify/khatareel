package com.kathareel.monitor;

import com.kathareel.config.Span;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Counts and times everything the app does since it started, from finished spans. */
public final class Metrics {

    /** Enough for a fair picture of recent speed, and small enough to forget old problems. */
    private static final int TIMES_KEPT = 200;

    private final Map<String, Series> seriesByName = new ConcurrentHashMap<>();

    public void record(Span span) {
        seriesByName.computeIfAbsent(span.name(), name -> new Series()).add(span);
    }

    /** One line per kind of work, slowest first. */
    public List<Summary> summaries() {
        return seriesByName.entrySet().stream()
                .map(entry -> entry.getValue().summary(entry.getKey()))
                .sorted(Comparator.comparingLong(Summary::typicalMilliseconds).reversed())
                .toList();
    }

    /** The text format that Prometheus reads. */
    public String prometheus() {
        StringBuilder text = new StringBuilder("# TYPE kathareel_work_total counter\n");
        List<Summary> summaries = summaries();
        for (Summary each : summaries) {
            text.append(line("kathareel_work_total", each.name(), "", each.count()));
        }
        text.append("# TYPE kathareel_failures_total counter\n");
        for (Summary each : summaries) {
            text.append(line("kathareel_failures_total", each.name(), "", each.failures()));
        }
        text.append("# TYPE kathareel_seconds gauge\n");
        for (Summary each : summaries) {
            text.append(line("kathareel_seconds", each.name(), ",quantile=\"0.5\"",
                    each.typicalMilliseconds() / 1000.0));
            text.append(line("kathareel_seconds", each.name(), ",quantile=\"0.95\"",
                    each.slowMilliseconds() / 1000.0));
        }
        return text.toString();
    }

    private static String line(String metric, String work, String moreLabels, Object value) {
        String label = work.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
        return String.format(Locale.ROOT, "%s{work=\"%s\"%s} %s%n", metric, label, moreLabels, value);
    }

    /**
     * @param typicalMilliseconds half of the recent calls were faster
     * @param slowMilliseconds    19 of 20 recent calls were faster
     */
    public record Summary(String name, long count, long failures, long typicalMilliseconds, long slowMilliseconds) {
    }

    private static final class Series {

        private final Deque<Long> times = new ArrayDeque<>();
        private long count;
        private long failures;

        synchronized void add(Span span) {
            count++;
            failures += span.failed() ? 1 : 0;
            times.addLast(span.milliseconds());
            if (times.size() > TIMES_KEPT) {
                times.removeFirst();
            }
        }

        synchronized Summary summary(String name) {
            List<Long> sorted = times.stream().sorted().toList();
            return new Summary(name, count, failures, at(sorted, 0.5), at(sorted, 0.95));
        }

        private static long at(List<Long> sorted, double share) {
            return sorted.get((int) Math.ceil(share * sorted.size()) - 1);
        }
    }
}
