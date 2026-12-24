package com.kathareel.tool;

/** A program on this computer failed. {@link #retryable()} says whether trying again can help. */
public final class ToolException extends RuntimeException {

    private final boolean retryable;

    public ToolException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean retryable() {
        return retryable;
    }
}
