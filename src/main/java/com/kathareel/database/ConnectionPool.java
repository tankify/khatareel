package com.kathareel.database;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Deque;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;

/**
 * Keeps a few database connections open, because opening one takes longer than most queries.
 * It also limits how many exist, so a busy moment cannot overload the database.
 */
final class ConnectionPool {

    private static final Duration MAX_WAIT = Duration.ofSeconds(10);
    private static final Duration CHECK_AFTER_IDLE = Duration.ofSeconds(30);
    private static final int CHECK_SECONDS = 2;

    private final DataSource source;
    private final Semaphore permits;
    private final Deque<Idle> idle = new ConcurrentLinkedDeque<>();

    ConnectionPool(DataSource source, int maxConnections) {
        this.source = source;
        this.permits = new Semaphore(maxConnections);
    }

    /** Every connection taken must go to {@link #giveBack} or {@link #discard}. */
    Connection take() throws SQLException {
        waitForPermit();
        boolean taken = false;
        try {
            Connection connection = usableIdleConnection();
            if (connection == null) {
                connection = source.getConnection();
                connection.setAutoCommit(false);
            }
            taken = true;
            return connection;
        } finally {
            if (!taken) {
                permits.release();
            }
        }
    }

    void giveBack(Connection connection) {
        idle.push(new Idle(connection, System.nanoTime()));
        permits.release();
    }

    void discard(Connection connection) {
        closeQuietly(connection);
        permits.release();
    }

    void close() {
        for (Idle next = idle.poll(); next != null; next = idle.poll()) {
            closeQuietly(next.connection());
        }
    }

    private void waitForPermit() throws SQLException {
        try {
            if (!permits.tryAcquire(MAX_WAIT.toMillis(), TimeUnit.MILLISECONDS)) {
                throw new SQLException("all connections are busy");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("stopped while waiting for a connection", e);
        }
    }

    /** The database may have restarted while a connection was idle, so old ones are checked first. */
    private Connection usableIdleConnection() throws SQLException {
        for (Idle next = idle.poll(); next != null; next = idle.poll()) {
            boolean fresh = System.nanoTime() - next.since() < CHECK_AFTER_IDLE.toNanos();
            if (fresh || isAlive(next.connection())) {
                return next.connection();
            }
            closeQuietly(next.connection());
        }
        return null;
    }

    private static boolean isAlive(Connection connection) throws SQLException {
        if (!connection.isValid(CHECK_SECONDS)) {
            return false;
        }
        connection.rollback(); // the check itself opened a transaction
        return true;
    }

    private static void closeQuietly(Connection connection) {
        try {
            connection.close();
        } catch (SQLException e) {
            // It is thrown away either way.
        }
    }

    private record Idle(Connection connection, long since) {
    }
}
