package com.kathareel.modelgateway.application;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;

/**
 * Stops calling a service that keeps failing, so that nobody waits for it and it can recover.
 * After the rest time one call may try it again: if that works the breaker closes, otherwise it rests once more.
 */
public final class CircuitBreaker {

    private static final System.Logger LOG = System.getLogger(CircuitBreaker.class.getName());

    private final String service;
    private final int failuresToOpen;
    private final Duration restTime;
    private final InstantSource clock;

    private int failuresInARow;
    private Instant restingUntil = Instant.MIN;

    public CircuitBreaker(String service, int failuresToOpen, Duration restTime, InstantSource clock) {
        this.service = service;
        this.failuresToOpen = failuresToOpen;
        this.restTime = restTime;
        this.clock = clock;
    }

    public String service() {
        return service;
    }

    /** Is the service resting? */
    public synchronized boolean isOpen() {
        return restingUntil.isAfter(clock.instant());
    }

    public synchronized State state() {
        if (isOpen()) {
            return State.OPEN;
        }
        return failuresInARow >= failuresToOpen ? State.HALF_OPEN : State.CLOSED;
    }

    public synchronized void succeeded() {
        failuresInARow = 0;
        restingUntil = Instant.MIN;
    }

    public synchronized void failed() {
        failuresInARow++;
        if (failuresInARow >= failuresToOpen) {
            restingUntil = clock.instant().plus(restTime);
            LOG.log(System.Logger.Level.WARNING, "{0} keeps failing, leaving it alone for {1} seconds",
                    service, restTime.toSeconds());
        }
    }

    /** CLOSED: calls go through. OPEN: the service rests. HALF_OPEN: the next call decides. */
    public enum State {
        CLOSED,
        OPEN,
        HALF_OPEN
    }
}
