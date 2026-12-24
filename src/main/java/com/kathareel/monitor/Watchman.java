package com.kathareel.monitor;

import com.kathareel.config.Trace;
import com.kathareel.monitor.Health.Check;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Looks at the health checks every half minute and raises an alert when one fails. */
public final class Watchman {

    private static final System.Logger LOG = System.getLogger(Watchman.class.getName());
    private static final Duration EVERY = Duration.ofSeconds(30);

    private final Health health;
    private final Alerts alerts;
    private final ScheduledExecutorService timer =
            Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("watchman").factory());

    public Watchman(Health health, Alerts alerts) {
        this.health = health;
        this.alerts = alerts;
    }

    public void start() {
        timer.scheduleWithFixedDelay(this::lookSafely, EVERY.toSeconds(), EVERY.toSeconds(), TimeUnit.SECONDS);
    }

    public void stop() {
        timer.shutdownNow();
    }

    void look() {
        health.checks().stream()
                .filter(check -> !check.healthy())
                .forEach(check -> alerts.raise(check.name() + " has a problem", describe(check)));
    }

    private void lookSafely() {
        Trace.start();
        try {
            look();
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "The health checks failed: {0}", e.getMessage());
        }
    }

    private static String describe(Check check) {
        return check.details() + (check.needed() ? ". KathaReel cannot work until this is solved." : ".");
    }
}
