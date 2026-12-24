package com.kathareel.guard;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Map;

/**
 * Token bucket: each person has a full bucket, every request takes one token, and tokens flow back steadily.
 * Short bursts are fine; a steady flood is not.
 */
public final class RateLimiter {

    /** Full buckets hold no information, so they are dropped when the map grows. */
    private static final int BUCKETS_BEFORE_CLEANING = 10_000;

    private final int capacity;
    private final Duration refillTime;
    private final InstantSource clock;
    private final Map<String, Bucket> buckets = new HashMap<>();

    /**
     * @param capacity   the biggest burst allowed
     * @param refillTime how long an empty bucket takes to fill up again
     */
    public RateLimiter(int capacity, Duration refillTime, InstantSource clock) {
        this.capacity = capacity;
        this.refillTime = refillTime;
        this.clock = clock;
    }

    /** @throws RateLimitException if this key used all its tokens */
    public synchronized void take(String key) {
        Instant now = clock.instant();
        double tokens = tokensOf(key, now);
        if (tokens < 1) {
            double secondsPerToken = refillTime.toMillis() / 1000.0 / capacity;
            throw new RateLimitException((int) Math.max(1, Math.ceil((1 - tokens) * secondsPerToken)));
        }
        if (buckets.size() >= BUCKETS_BEFORE_CLEANING) {
            buckets.keySet().removeIf(each -> tokensOf(each, now) >= capacity);
        }
        buckets.put(key, new Bucket(tokens - 1, now));
    }

    private double tokensOf(String key, Instant now) {
        Bucket bucket = buckets.get(key);
        if (bucket == null) {
            return capacity;
        }
        double refilled = (double) Duration.between(bucket.at(), now).toMillis() / refillTime.toMillis() * capacity;
        return Math.min(capacity, bucket.tokens() + refilled);
    }

    private record Bucket(double tokens, Instant at) {
    }
}
