package com.kathareel.guard;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Notices when one person keeps hitting guardrails, and then pauses everything they could change.
 * One blocked text is usually an accident; several in a row are not.
 */
public final class Tripwire {

    private static final int HITS_TO_PAUSE = 3;
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final Duration PAUSE = Duration.ofMinutes(15);

    private final InstantSource clock;
    private final BiConsumer<String, String> onHit;
    private final Map<String, Deque<Instant>> hits = new HashMap<>();
    private final Map<String, Instant> pausedUntil = new HashMap<>();

    /** @param onHit told the person's name and what happened, for example to alert the admin */
    public Tripwire(InstantSource clock, BiConsumer<String, String> onHit) {
        this.clock = clock;
        this.onHit = onHit;
    }

    public void hit(String person, String topic) {
        boolean paused = record(person);
        onHit.accept(person, "Blocked text about " + topic
                + (paused ? ". Changes are paused for " + PAUSE.toMinutes() + " minutes." : "."));
    }

    /** @throws GuardrailException while this person is paused */
    public synchronized void requireNotPaused(String person) {
        if (pausedUntil.getOrDefault(person, Instant.MIN).isAfter(clock.instant())) {
            throw new GuardrailException("too many blocked texts",
                    "Too many of your texts were blocked, so changes are paused for up to "
                            + PAUSE.toMinutes() + " minutes. You can still look at everything.");
        }
    }

    private synchronized boolean record(String person) {
        Instant now = clock.instant();
        Deque<Instant> recent = hits.computeIfAbsent(person, name -> new ArrayDeque<>());
        recent.removeIf(time -> time.isBefore(now.minus(WINDOW)));
        recent.add(now);
        if (recent.size() < HITS_TO_PAUSE) {
            return false;
        }
        recent.clear();
        pausedUntil.put(person, now.plus(PAUSE));
        return true;
    }
}
