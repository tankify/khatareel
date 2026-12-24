package com.kathareel;

import com.kathareel.config.Logs;
import com.kathareel.config.Settings;
import com.kathareel.config.Span;
import com.kathareel.config.Trace;
import com.kathareel.database.Database;
import com.kathareel.modelgateway.application.CircuitBreakers;
import com.kathareel.monitor.Alerts;
import com.kathareel.monitor.DatabaseLog;
import com.kathareel.monitor.Health;
import com.kathareel.monitor.LogRepository;
import com.kathareel.monitor.Metrics;
import com.kathareel.monitor.SpanRepository;
import com.kathareel.monitor.Watchman;
import java.nio.file.Path;
import java.time.Duration;
import java.time.InstantSource;

/** Connects the parts that watch the app while it runs. */
record Monitoring(CircuitBreakers breakers, Health health, Metrics metrics, Alerts alerts, SpanRepository spans,
                  LogRepository logs, DatabaseLog databaseLog, Watchman watchman) {

    private static final Duration KEEP_HISTORY = Duration.ofDays(14);

    static Monitoring create(Settings settings, Database database, Path dataFolder) {
        InstantSource clock = InstantSource.system();
        CircuitBreakers breakers = new CircuitBreakers(clock);
        Health health = new Health(database, dataFolder, breakers);
        Alerts alerts = new Alerts(database, Alerts.channelsIn(settings), clock);
        LogRepository logs = new LogRepository(database);
        return new Monitoring(breakers, health, new Metrics(), alerts, new SpanRepository(database),
                logs, new DatabaseLog(logs), new Watchman(health, alerts));
    }

    void start() {
        spans.deleteOlderThan(KEEP_HISTORY);
        logs.deleteOlderThan(KEEP_HISTORY);
        Logs.alsoSendTo(databaseLog);
        Trace.sendSpansTo(this::record);
        watchman.start();
    }

    /** Call this before the database closes. */
    void stop() {
        watchman.stop();
        databaseLog.close();
    }

    /** Reading a page is counted but not saved: there are many of these, and they rarely explain a problem. */
    private void record(Span span) {
        metrics.record(span);
        if (!span.name().startsWith("GET ")) {
            spans.save(span);
        }
    }
}
