package com.kathareel.guard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.ManualClock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LimitsTest {

    private final ManualClock clock = new ManualClock();

    @Test
    void refillsTokensSteadilyAndKeepsPeopleApart() {
        RateLimiter limiter = new RateLimiter(2, Duration.ofSeconds(60), clock);
        limiter.take("Chirag");
        limiter.take("Chirag");

        RateLimitException e = assertThrows(RateLimitException.class, () -> limiter.take("Chirag"));
        assertEquals(30, e.retryAfterSeconds());
        limiter.take("Admin");

        clock.advance(Duration.ofSeconds(30));
        limiter.take("Chirag");
        assertThrows(RateLimitException.class, () -> limiter.take("Chirag"));
    }

    @Test
    void pausesAPersonAfterThreeBlockedTextsInTenMinutes() {
        List<String> alerts = new ArrayList<>();
        Tripwire tripwire = new Tripwire(clock, (person, event) -> alerts.add(event));

        tripwire.hit("Chirag", "hate");
        clock.advance(Duration.ofMinutes(11)); // the first one is now too old to count
        tripwire.hit("Chirag", "hate");
        tripwire.hit("Chirag", "hate");
        tripwire.requireNotPaused("Chirag");
        tripwire.hit("Chirag", "hate");

        assertThrows(GuardrailException.class, () -> tripwire.requireNotPaused("Chirag"));
        tripwire.requireNotPaused("Admin");
        assertEquals(4, alerts.size());
        assertTrue(alerts.get(3).contains("paused"));

        clock.advance(Duration.ofMinutes(16));
        tripwire.requireNotPaused("Chirag");
    }
}
