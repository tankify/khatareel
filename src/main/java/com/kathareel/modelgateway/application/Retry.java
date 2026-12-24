package com.kathareel.modelgateway.application;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/** Repeats a model call with growing waits, but only when trying again can help. */
public final class Retry {

    private static final System.Logger LOG = System.getLogger(Retry.class.getName());

    private final int maxAttempts;
    private final Duration firstWait;

    public Retry(int maxAttempts, Duration firstWait) {
        this.maxAttempts = maxAttempts;
        this.firstWait = firstWait;
    }

    public static Retry never() {
        return new Retry(1, Duration.ZERO);
    }

    /** @param name what is being called, for the log */
    public <T> T call(String name, Supplier<T> modelCall) {
        Duration wait = firstWait;
        for (int attempt = 1; ; attempt++) {
            try {
                return modelCall.get();
            } catch (ModelException e) {
                if (!e.retryable() || attempt >= maxAttempts) {
                    throw e;
                }
                LOG.log(System.Logger.Level.WARNING, "Attempt {0} of {1} for {2} failed, waiting {3} ms: {4}",
                        attempt, maxAttempts, name, wait.toMillis(), e.getMessage());
                pause(withJitter(wait));
                wait = wait.multipliedBy(2);
            }
        }
    }

    /** Up to half longer, so that many waiting calls do not all come back in the same moment. */
    private static Duration withJitter(Duration wait) {
        return wait.plusMillis(ThreadLocalRandom.current().nextLong(wait.toMillis() / 2 + 1));
    }

    private static void pause(Duration wait) {
        try {
            Thread.sleep(wait);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ModelException("Stopped while waiting to retry", false, e);
        }
    }
}
