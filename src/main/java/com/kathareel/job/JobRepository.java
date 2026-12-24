package com.kathareel.job;

import com.kathareel.database.Database;
import com.kathareel.job.Job.Status;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The queue, as a PostgreSQL table. Rows are taken with SKIP LOCKED, so many workers never get the same job, and
 * every change by a worker checks that the job is still its own.
 */
final class JobRepository {

    private final Database database;

    JobRepository(Database database) {
        this.database = database;
    }

    /** Adds the job, or returns the one that is already waiting or running for the same subject. */
    Job add(String kind, UUID subjectId, String title, String createdBy, String traceId) {
        return database.inTransaction(connection -> {
            try (PreparedStatement insert = connection.prepareStatement("""
                    INSERT INTO jobs (id, kind, subject_id, title, status, created_by, trace_id)
                    VALUES (?, ?, ?, ?, 'WAITING', ?, ?)
                    ON CONFLICT (kind, subject_id) WHERE status IN ('WAITING', 'RUNNING')
                    DO UPDATE SET title = excluded.title RETURNING *""")) {
                insert.setObject(1, UUID.randomUUID());
                insert.setString(2, kind);
                insert.setObject(3, subjectId);
                insert.setString(4, title);
                insert.setString(5, createdBy);
                insert.setString(6, traceId);
                return readJobs(insert).get(0);
            }
        });
    }

    Optional<Job> takeNext(String worker) {
        return database.inTransaction(connection -> {
            try (PreparedStatement take = connection.prepareStatement("""
                    UPDATE jobs SET status = 'RUNNING', worker = ?, heartbeat_at = now(), attempts = attempts + 1
                    WHERE id = (SELECT id FROM jobs WHERE status = 'WAITING' AND run_after <= now()
                                ORDER BY created_at LIMIT 1 FOR UPDATE SKIP LOCKED)
                    RETURNING *""")) {
                take.setString(1, worker);
                return readJobs(take).stream().findFirst();
            }
        });
    }

    /** @return false if this worker no longer owns the job */
    boolean saveStep(UUID jobId, String worker, String step) {
        return change("UPDATE jobs SET step = ?, heartbeat_at = now()"
                + " WHERE id = ? AND worker = ? AND status = 'RUNNING'", step, jobId, worker) == 1;
    }

    void heartbeat(String worker) {
        change("UPDATE jobs SET heartbeat_at = now() WHERE worker = ? AND status = 'RUNNING'", worker);
    }

    void finish(UUID jobId, String worker, Status status, String error) {
        change("UPDATE jobs SET status = ?, error = ?, finished_at = now()"
                + " WHERE id = ? AND worker = ? AND status = 'RUNNING'", status.name(), error, jobId, worker);
    }

    void tryLater(UUID jobId, String worker, String reason, Duration wait) {
        change("UPDATE jobs SET status = 'WAITING', step = ?, run_after = now() + make_interval(secs => ?)"
                        + " WHERE id = ? AND worker = ? AND status = 'RUNNING'",
                reason, (double) wait.toSeconds(), jobId, worker);
    }

    /** Puts a worker's jobs back in the queue when it stops in an orderly way. That is no failed attempt. */
    void release(String worker) {
        change("UPDATE jobs SET status = 'WAITING', step = 'Waiting to go on', attempts = attempts - 1"
                + " WHERE worker = ? AND status = 'RUNNING'", worker);
    }

    /** Finds jobs whose worker went silent, for example because the computer was switched off. */
    int rescueLost(Duration silence, int maxAttempts) {
        double seconds = silence.toSeconds();
        change("UPDATE jobs SET status = 'FAILED', finished_at = now(),"
                + " error = 'The app stopped several times during this job.'"
                + " WHERE status = 'RUNNING' AND heartbeat_at < now() - make_interval(secs => ?) AND attempts >= ?",
                seconds, maxAttempts);
        return change("UPDATE jobs SET status = 'WAITING', step = 'Waiting to go on'"
                + " WHERE status = 'RUNNING' AND heartbeat_at < now() - make_interval(secs => ?)", seconds);
    }

    boolean cancel(UUID jobId) {
        return change("UPDATE jobs SET status = 'CANCELLED', finished_at = now()"
                + " WHERE id = ? AND status IN ('WAITING', 'RUNNING')", jobId) == 1;
    }

    List<Job> findRecent(String createdBy, int limit) {
        return database.inTransaction(connection -> {
            try (PreparedStatement query = connection.prepareStatement("""
                    SELECT * FROM jobs WHERE created_by = ?
                    ORDER BY (status IN ('WAITING', 'RUNNING')) DESC, created_at DESC
                    LIMIT ?""")) {
                query.setString(1, createdBy);
                query.setInt(2, limit);
                return readJobs(query);
            }
        });
    }

    private int change(String sql, Object... values) {
        return database.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (int i = 0; i < values.length; i++) {
                    statement.setObject(i + 1, values[i]);
                }
                return statement.executeUpdate();
            }
        });
    }

    private static List<Job> readJobs(PreparedStatement query) throws SQLException {
        List<Job> jobs = new ArrayList<>();
        try (ResultSet row = query.executeQuery()) {
            while (row.next()) {
                jobs.add(new Job(row.getObject("id", UUID.class), row.getString("kind"),
                        row.getObject("subject_id", UUID.class), row.getString("title"),
                        Status.valueOf(row.getString("status")), row.getString("step"), row.getInt("attempts"),
                        row.getString("error"), row.getString("created_by"), row.getString("trace_id"),
                        row.getObject("created_at", OffsetDateTime.class).toInstant()));
            }
        }
        return jobs;
    }
}
