package com.kathareel.monitor;

import com.kathareel.config.Settings;
import com.kathareel.config.Trace;
import com.kathareel.database.Database;
import java.net.URI;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Tells people about problems: saved for the Admin page, and sent through every channel. */
public final class Alerts {

    private static final System.Logger LOG = System.getLogger(Alerts.class.getName());
    private static final Duration QUIET_TIME = Duration.ofMinutes(15);
    private static final int RECENT_LIMIT = 20;

    private final Database database;
    private final List<AlertChannel> channels;
    private final InstantSource clock;
    private final Map<String, Instant> lastSent = new HashMap<>();

    public Alerts(Database database, List<AlertChannel> channels, InstantSource clock) {
        this.database = database;
        this.channels = List.copyOf(channels);
        this.clock = clock;
    }

    /** The Mac's own notifications, and an address from the settings if there is one. */
    public static List<AlertChannel> channelsIn(Settings settings) {
        List<AlertChannel> channels = new ArrayList<>(List.of(new MacNotification()));
        settings.find("KATHAREEL_ALERT_WEBHOOK").map(URI::create).map(WebhookAlert::new).ifPresent(channels::add);
        return channels;
    }

    /** Returns at once. The same subject is sent only once in 15 minutes, so a storm does not bury people. */
    public void raise(String subject, String message) {
        Alert alert = new Alert(subject, message, Trace.current(), clock.instant());
        if (sentRecently(alert)) {
            return;
        }
        LOG.log(System.Logger.Level.WARNING, "ALERT {0}: {1}", subject, message);
        Thread.startVirtualThread(() -> {
            Trace.resume(alert.traceId());
            safely("save", () -> save(alert));
            channels.forEach(channel -> safely("send", () -> channel.send(alert)));
        });
    }

    public List<Alert> findRecent() {
        return database.inTransaction(connection -> {
            List<Alert> alerts = new ArrayList<>();
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT * FROM alerts ORDER BY created_at DESC LIMIT " + RECENT_LIMIT);
                    ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    alerts.add(new Alert(row.getString("subject"), row.getString("message"),
                            row.getString("trace_id"),
                            row.getObject("created_at", OffsetDateTime.class).toInstant()));
                }
            }
            return alerts;
        });
    }

    private synchronized boolean sentRecently(Alert alert) {
        Instant last = lastSent.get(alert.subject());
        if (last != null && last.plus(QUIET_TIME).isAfter(alert.createdAt())) {
            return true;
        }
        lastSent.put(alert.subject(), alert.createdAt());
        return false;
    }

    private void save(Alert alert) {
        database.inTransaction(connection -> {
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO alerts (subject, message, trace_id, created_at) VALUES (?, ?, ?, ?)")) {
                insert.setString(1, alert.subject());
                insert.setString(2, alert.message());
                insert.setString(3, alert.traceId());
                insert.setObject(4, alert.createdAt().atOffset(ZoneOffset.UTC));
                return insert.executeUpdate();
            }
        });
    }

    /** One broken channel must not stop the others. */
    private static void safely(String what, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "Could not {0} an alert: {1}", what, e.getMessage());
        }
    }
}
