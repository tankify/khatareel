package com.kathareel.job;

import java.time.Instant;
import java.util.UUID;

/**
 * Long work that runs in the background.
 *
 * @param kind      which {@link JobHandler} does it
 * @param subjectId what it is about, such as an episode
 * @param step      what it is doing now, for people to read
 * @param traceId   the trace of the click that asked for it
 */
public record Job(UUID id, String kind, UUID subjectId, String title, Status status, String step, int attempts,
                  String error, String createdBy, String traceId, Instant createdAt) {

    /** WAITING -> RUNNING -> DONE, FAILED or CANCELLED. A running job goes back to WAITING when its worker is lost. */
    public enum Status {
        WAITING,
        RUNNING,
        DONE,
        FAILED,
        CANCELLED
    }
}
