package com.kathareel.monitor;

import com.kathareel.config.Span;
import com.kathareel.database.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** Keeps finished spans, so that a trace ID from an error message or a job can be looked up later. */
public final class SpanRepository {

    private final Database database;

    public SpanRepository(Database database) {
        this.database = database;
    }

    public void save(Span span) {
        database.inTransaction(connection -> {
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO spans (trace_id, name, started_at, milliseconds, error) VALUES (?, ?, ?, ?, ?)")) {
                insert.setString(1, span.traceId());
                insert.setString(2, span.name());
                insert.setObject(3, span.startedAt().atOffset(ZoneOffset.UTC));
                insert.setLong(4, span.milliseconds());
                insert.setString(5, span.error());
                return insert.executeUpdate();
            }
        });
    }

    /** Everything that belongs to one trace, in the order it started. */
    public List<Span> findByTrace(String traceId) {
        return database.inTransaction(connection -> {
            List<Span> spans = new ArrayList<>();
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT * FROM spans WHERE trace_id = ? ORDER BY started_at, id LIMIT 500")) {
                query.setString(1, traceId);
                try (ResultSet row = query.executeQuery()) {
                    while (row.next()) {
                        spans.add(new Span(traceId, row.getString("name"),
                                row.getObject("started_at", OffsetDateTime.class).toInstant(),
                                row.getLong("milliseconds"), row.getString("error")));
                    }
                }
            }
            return spans;
        });
    }

    public void deleteOlderThan(Duration age) {
        database.inTransaction(connection -> {
            try (PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM spans WHERE started_at < now() - make_interval(secs => ?)")) {
                delete.setDouble(1, age.toSeconds());
                return delete.executeUpdate();
            }
        });
    }
}
