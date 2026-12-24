package com.kathareel.modelgateway.application;

/** A model call failed. {@link #retryable()} says whether trying again can help. */
public final class ModelException extends RuntimeException {

    private final boolean retryable;

    public ModelException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public ModelException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean retryable() {
        return retryable;
    }
}
