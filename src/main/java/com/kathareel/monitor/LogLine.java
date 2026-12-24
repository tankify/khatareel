package com.kathareel.monitor;

import java.time.Instant;

/**
 * One line that the app logged.
 *
 * @param source the class that wrote it
 * @param error  the stack trace, or empty
 */
public record LogLine(Instant loggedAt, String level, String traceId, String source, String message, String error) {
}
