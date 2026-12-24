package com.kathareel.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/** Logs readable lines to the terminal and JSON lines, which tools can search, to files. Both have the trace ID. */
public final class Logs {

    private static final int FILE_BYTES = 5_000_000;
    private static final int FILES_KEPT = 5;
    private static final Formatter MESSAGES = new TerminalFormat();

    private Logs() {
    }

    public static void addTraceIds() {
        for (Handler handler : Logger.getLogger("").getHandlers()) {
            handler.setFormatter(new TerminalFormat());
        }
    }

    /** Older files are removed on their own. */
    public static void alsoWriteTo(Path folder) {
        try {
            Files.createDirectories(folder);
            FileHandler file = new FileHandler(folder.resolve("kathareel.%g.log").toString(),
                    FILE_BYTES, FILES_KEPT, true);
            file.setEncoding("UTF-8");
            file.setFormatter(new JsonFormat());
            Logger.getLogger("").addHandler(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write logs in " + folder, e);
        }
    }

    public static String stackTrace(Throwable error) {
        StringWriter text = new StringWriter();
        error.printStackTrace(new PrintWriter(text, true));
        return text.toString();
    }

    /** The message with its values filled in. */
    public static String messageOf(LogRecord entry) {
        return MESSAGES.formatMessage(entry);
    }

    /** Sends every log line to one more place, too. */
    public static void alsoSendTo(Handler handler) {
        Logger.getLogger("").addHandler(handler);
    }

    private static final class TerminalFormat extends Formatter {

        @Override
        public String format(LogRecord entry) {
            String line = String.format("%1$tT %2$s [trace %3$s] %4$s%n",
                    entry.getMillis(), entry.getLevel(), Trace.current(), formatMessage(entry));
            return entry.getThrown() == null ? line : line + stackTrace(entry.getThrown());
        }
    }

    private static final class JsonFormat extends Formatter {

        private final ObjectMapper json = new ObjectMapper();

        @Override
        public String format(LogRecord entry) {
            Map<String, String> fields = new LinkedHashMap<>();
            fields.put("time", entry.getInstant().toString());
            fields.put("level", entry.getLevel().getName());
            fields.put("trace", Trace.current());
            fields.put("from", String.valueOf(entry.getLoggerName()));
            fields.put("message", formatMessage(entry));
            if (entry.getThrown() != null) {
                fields.put("error", stackTrace(entry.getThrown()));
            }
            try {
                return json.writeValueAsString(fields) + "\n";
            } catch (JsonProcessingException e) {
                return "{\"message\":\"A log line could not be written\"}\n";
            }
        }
    }
}
