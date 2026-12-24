package com.kathareel.modelgateway.application;

import com.kathareel.config.Trace;
import java.time.Duration;
import java.util.function.Supplier;

/** What surrounds every call to a model or tool: a circuit breaker, retries and a timed span. */
public final class ProtectedCall {

    private static final int FAILURES_TO_OPEN = 3;
    private static final Duration REST_TIME = Duration.ofMinutes(1);

    private final CircuitBreaker breaker;
    private final Retry retry;

    public ProtectedCall(CircuitBreaker breaker, Retry retry) {
        this.breaker = breaker;
        this.retry = retry;
    }

    public static ProtectedCall around(String service, CircuitBreakers breakers, Retry retry) {
        return new ProtectedCall(breakers.create(service, FAILURES_TO_OPEN, REST_TIME), retry);
    }

    public <T> T run(Supplier<T> call) {
        return retry.call(breaker.service(), () -> runOnce(call));
    }

    private <T> T runOnce(Supplier<T> call) {
        if (breaker.isOpen()) {
            throw new ModelException(breaker.service() + " failed several times in a row and is resting for a minute. "
                    + "Try again soon.", true);
        }
        try {
            T result = Trace.span(breaker.service(), call);
            breaker.succeeded();
            return result;
        } catch (ModelException e) {
            if (e.retryable()) {
                breaker.failed(); // a wrong key or a bad request says nothing about the service's health
            }
            throw e;
        }
    }
}
