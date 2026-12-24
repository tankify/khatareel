package com.kathareel.monitor;

import com.kathareel.config.Logs;
import com.kathareel.config.Trace;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;

/**
 * Copies log lines to the database once a second, on a thread of its own. So logging never slows the work down, and
 * when the database is away nothing breaks: the same lines are always in the terminal and in data/logs.
 */
public final class DatabaseLog extends Handler {

    private static final int MAX_WAITING = 5_000;
    private static final int MAX_MESSAGE_LENGTH = 4_000;
    private static final Duration SAVE_EVERY = Duration.ofSeconds(1);

    private final LogRepository repository;
    private final BlockingQueue<LogLine> waiting = new LinkedBlockingQueue<>(MAX_WAITING);
    private final ScheduledExecutorService timer =
            Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("log-saver").factory());

    public DatabaseLog(LogRepository repository) {
        this.repository = repository;
        setLevel(Level.INFO);
        timer.scheduleWithFixedDelay(this::flush, SAVE_EVERY.toMillis(), SAVE_EVERY.toMillis(), TimeUnit.MILLISECONDS);
    }

    @Override
    public void publish(LogRecord entry) {
        if (!isLoggable(entry)) {
            return;
        }
        String source = String.valueOf(entry.getLoggerName());
        waiting.offer(new LogLine(entry.getInstant(), entry.getLevel().getName(), Trace.current(),
                source.substring(source.lastIndexOf('.') + 1), shorten(Logs.messageOf(entry)),
                shorten(entry.getThrown() == null ? "" : Logs.stackTrace(entry.getThrown()))));
    }

    @Override
    public synchronized void flush() {
        List<LogLine> lines = new ArrayList<>();
        waiting.drainTo(lines);
        if (lines.isEmpty()) {
            return;
        }
        try {
            repository.save(lines);
        } catch (RuntimeException e) {
            // Logging this problem would only make more lines that cannot be saved. The files have these lines.
        }
    }

    /** Saves what is left. */
    @Override
    public void close() {
        timer.shutdown();
        flush();
    }

    /** PostgreSQL cannot store the character zero in a text. */
    private static String shorten(String text) {
        String clean = text.replace("\0", "");
        return clean.length() <= MAX_MESSAGE_LENGTH ? clean : clean.substring(0, MAX_MESSAGE_LENGTH);
    }
}
