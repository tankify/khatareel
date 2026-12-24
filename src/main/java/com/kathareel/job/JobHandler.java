package com.kathareel.job;

import java.util.UUID;

/**
 * Does one kind of job. A job can stop at any moment and start again, on this computer or another, so a handler
 * saves every result at once and does only what is still missing.
 */
public interface JobHandler {

    String kind();

    void run(UUID subjectId, Progress progress);

    /** Tells people how far the job is. */
    interface Progress {

        /** Call this before each step. It throws when the job was cancelled, which ends the job. */
        void step(String description);
    }
}
