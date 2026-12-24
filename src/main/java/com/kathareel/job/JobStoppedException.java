package com.kathareel.job;

/** The job was cancelled, or another worker took it over. Not a failure. */
final class JobStoppedException extends RuntimeException {

    JobStoppedException() {
        super("The job was stopped.");
    }
}
