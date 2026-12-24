package com.kathareel.modelgateway.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.ManualClock;
import com.kathareel.modelgateway.application.CircuitBreaker.State;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ProtectedCallTest {

    private final ManualClock clock = new ManualClock();
    private final CircuitBreakers breakers = new CircuitBreakers(clock);
    private final ProtectedCall call = ProtectedCall.around("a service", breakers, Retry.never());
    private final AtomicInteger calls = new AtomicInteger();

    @Test
    void stopsCallingAfterThreeFailuresAndTriesAgainLater() {
        failTimes(3, true);
        assertEquals(State.OPEN, breakers.all().get(0).state());

        ModelException e = assertThrows(ModelException.class, () -> call.run(this::work));
        assertTrue(e.getMessage().contains("resting"));
        assertEquals(3, calls.get());

        clock.advance(Duration.ofMinutes(1));
        assertEquals(State.HALF_OPEN, breakers.all().get(0).state());
        assertEquals("done", call.run(this::work));
        assertEquals(State.CLOSED, breakers.all().get(0).state());
    }

    @Test
    void restsAgainWhenTheTrialCallFails() {
        failTimes(3, true);
        clock.advance(Duration.ofMinutes(1));

        failTimes(1, true);

        assertEquals(State.OPEN, breakers.all().get(0).state());
    }

    @Test
    void aWrongKeyDoesNotOpenTheBreaker() {
        failTimes(5, false);

        assertEquals("done", call.run(this::work));
    }

    private void failTimes(int times, boolean retryable) {
        for (int i = 0; i < times; i++) {
            assertThrows(ModelException.class, () -> call.run(() -> {
                calls.incrementAndGet();
                throw new ModelException("broken", retryable);
            }));
        }
    }

    private String work() {
        calls.incrementAndGet();
        return "done";
    }
}
