package com.kathareel.config;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.UUID;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/** Gives each request a trace ID and puts it on every log line that request writes. */
public final class Trace {

    private static final ThreadLocal<String> CURRENT = ThreadLocal.withInitial(() -> "none");

    private Trace() {
    }

    public static String start() {
        String traceId = UUID.randomUUID().toString().substring(0, 8);
        CURRENT.set(traceId);
        return traceId;
    }

    public static String current() {
        return CURRENT.get();
    }

    public static void addToLogs() {
        for (Handler handler : Logger.getLogger("").getHandlers()) {
            handler.setFormatter(new TraceFormatter());
        }
    }

    private static final class TraceFormatter extends Formatter {

        @Override
        public String format(LogRecord entry) {
            String line = String.format("%1$tT %2$s [trace %3$s] %4$s%n",
                    entry.getMillis(), entry.getLevel(), current(), formatMessage(entry));
            return entry.getThrown() == null ? line : line + stackTrace(entry.getThrown());
        }

        private static String stackTrace(Throwable error) {
            StringWriter text = new StringWriter();
            error.printStackTrace(new PrintWriter(text, true));
            return text.toString();
        }
    }
}
