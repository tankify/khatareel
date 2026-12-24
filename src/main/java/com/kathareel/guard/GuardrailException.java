package com.kathareel.guard;

/** A guardrail stopped the work. Nothing that follows may run, and trying the same thing again cannot help. */
public final class GuardrailException extends RuntimeException {

    private final String topic;

    public GuardrailException(String topic, String message) {
        super(message);
        this.topic = topic;
    }

    /** The rule that was broken. Safe to log, unlike the text itself. */
    public String topic() {
        return topic;
    }
}
