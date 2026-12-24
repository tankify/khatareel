package com.kathareel.config;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Follows one piece of work through the whole app. Its ID is on every log line, in error messages, on jobs and on
 * timed spans, so everything that belongs to one click can be found again.
 */
public final class Trace {

    private static final System.Logger LOG = System.getLogger(Trace.class.getName());
    private static final String NONE = "none";
    private static final ThreadLocal<String> CURRENT = ThreadLocal.withInitial(() -> NONE);

    private static volatile Consumer<Span> listener = span -> { };

    private Trace() {
    }

    public static String start() {
        return resume(UUID.randomUUID().toString().substring(0, 8));
    }

    /** Goes on with a trace that started elsewhere, for example with the click that queued a job. */
    public static String resume(String traceId) {
        CURRENT.set(traceId);
        return traceId;
    }

    public static String current() {
        return CURRENT.get();
    }

    /** Makes work on another thread part of the current trace. */
    public static <T> Supplier<T> carry(Supplier<T> work) {
        String traceId = current();
        return () -> {
            resume(traceId);
            return work.get();
        };
    }

    /** Sends every finished span to monitoring. */
    public static void sendSpansTo(Consumer<Span> newListener) {
        listener = newListener;
    }

    /** Times a piece of work and reports how it ended. */
    public static <T> T span(String name, Supplier<T> work) {
        Instant started = Instant.now();
        long startedAt = System.nanoTime();
        String error = "";
        try {
            return work.get();
        } catch (RuntimeException e) {
            error = e.getMessage() == null ? e.toString() : e.getMessage();
            throw e;
        } finally {
            long milliseconds = Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
            report(new Span(current(), name, started, milliseconds, error));
        }
    }

    /** Monitoring must never break the work it watches. */
    private static void report(Span span) {
        try {
            listener.accept(span);
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "Could not record the span {0}: {1}", span.name(), e.getMessage());
        }
    }
}
