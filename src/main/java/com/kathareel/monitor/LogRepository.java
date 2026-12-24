package com.kathareel.monitor;

import com.kathareel.database.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** Log lines in PostgreSQL. */
public final class LogRepository {

    private static final int MAX_LINES_OF_TRACE = 500;
    private static final int MAX_PROBLEMS = 30;

    private final Database database;

    public LogRepository(Database database) {
        this.database = database;
    }

    void save(List<LogLine> lines) {
        database.inTransaction(connection -> {
            try (PreparedStatement insert = connection.prepareStatement("""
                    INSERT INTO log_lines (logged_at, level, trace_id, source, message, error)
                    VALUES (?, ?, ?, ?, ?, ?)""")) {
                for (LogLine line : lines) {
                    insert.setObject(1, line.loggedAt().atOffset(ZoneOffset.UTC));
                    insert.setString(2, line.level());
                    insert.setString(3, line.traceId());
                    insert.setString(4, line.source());
                    insert.setString(5, line.message());
                    insert.setString(6, line.error());
                    insert.addBatch();
                }
                return insert.executeBatch();
            }
        });
    }

    /** Everything logged in one trace, in order. */
    public List<LogLine> findByTrace(String traceId) {
        return database.inTransaction(connection -> {
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT * FROM log_lines WHERE trace_id = ? ORDER BY id LIMIT " + MAX_LINES_OF_TRACE)) {
                query.setString(1, traceId);
                return read(query);
            }
        });
    }

    /** The latest warnings and errors, newest first. */
    public List<LogLine> findProblems() {
        return database.inTransaction(connection -> {
            try (PreparedStatement query = connection.prepareStatement("SELECT * FROM log_lines"
                    + " WHERE level IN ('WARNING', 'SEVERE') ORDER BY id DESC LIMIT " + MAX_PROBLEMS)) {
                return read(query);
            }
        });
    }

    public void deleteOlderThan(Duration age) {
        database.inTransaction(connection -> {
            try (PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM log_lines WHERE logged_at < now() - make_interval(secs => ?)")) {
                delete.setDouble(1, age.toSeconds());
                return delete.executeUpdate();
            }
        });
    }

    private static List<LogLine> read(PreparedStatement query) throws SQLException {
        List<LogLine> lines = new ArrayList<>();
        try (ResultSet row = query.executeQuery()) {
            while (row.next()) {
                lines.add(new LogLine(row.getObject("logged_at", OffsetDateTime.class).toInstant(),
                        row.getString("level"), row.getString("trace_id"), row.getString("source"),
                        row.getString("message"), row.getString("error")));
            }
        }
        return lines;
    }
}
