package com.kathareel.monitor;

import java.time.Instant;

/**
 * Something a person should know about.
 *
 * @param subject a few words; alerts with the same subject are not repeated for a while
 */
public record Alert(String subject, String message, String traceId, Instant createdAt) {
}
