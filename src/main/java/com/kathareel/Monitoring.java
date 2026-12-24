package com.kathareel;

import com.kathareel.config.Settings;
import com.kathareel.config.Span;
import com.kathareel.config.Trace;
import com.kathareel.database.Database;
import com.kathareel.modelgateway.application.CircuitBreakers;
import com.kathareel.monitor.Alerts;
import com.kathareel.monitor.Health;
import com.kathareel.monitor.Metrics;
import com.kathareel.monitor.SpanRepository;
import com.kathareel.monitor.Watchman;
import java.nio.file.Path;
import java.time.Duration;
import java.time.InstantSource;

/** Connects the parts that watch the app while it runs. */
record Monitoring(CircuitBreakers breakers, Health health, Metrics metrics, Alerts alerts, SpanRepository spans,
                  Watchman watchman) {

    private static final Duration KEEP_SPANS = Duration.ofDays(14);

    static Monitoring create(Settings settings, Database database, Path dataFolder) {
        InstantSource clock = InstantSource.system();
        CircuitBreakers breakers = new CircuitBreakers(clock);
        Health health = new Health(database, dataFolder, breakers);
        Alerts alerts = new Alerts(database, Alerts.channelsIn(settings), clock);
        return new Monitoring(breakers, health, new Metrics(), alerts, new SpanRepository(database),
                new Watchman(health, alerts));
    }

    void start() {
        spans.deleteOlderThan(KEEP_SPANS);
        Trace.sendSpansTo(this::record);
        watchman.start();
    }

    /** Reading a page is counted but not saved: there are many of these, and they rarely explain a problem. */
    private void record(Span span) {
        metrics.record(span);
        if (!span.name().startsWith("GET ")) {
            spans.save(span);
        }
    }
}
