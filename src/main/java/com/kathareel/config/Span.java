package com.kathareel.config;

import java.time.Instant;

/**
 * One timed piece of work inside a trace, such as a model call.
 *
 * @param error what went wrong, or empty when it worked
 */
public record Span(String traceId, String name, Instant startedAt, long milliseconds, String error) {

    public boolean failed() {
        return !error.isEmpty();
    }
}
