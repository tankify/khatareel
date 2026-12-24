package com.kathareel.modelgateway.application;

import java.time.Duration;
import java.time.InstantSource;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Makes circuit breakers and remembers them, so that health checks can show them all. */
public final class CircuitBreakers {

    private final InstantSource clock;
    private final List<CircuitBreaker> all = new CopyOnWriteArrayList<>();

    public CircuitBreakers(InstantSource clock) {
        this.clock = clock;
    }

    public CircuitBreaker create(String service, int failuresToOpen, Duration restTime) {
        CircuitBreaker breaker = new CircuitBreaker(service, failuresToOpen, restTime, clock);
        all.add(breaker);
        return breaker;
    }

    public List<CircuitBreaker> all() {
        return List.copyOf(all);
    }
}
