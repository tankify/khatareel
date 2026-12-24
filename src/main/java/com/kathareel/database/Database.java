package com.kathareel.database;

import com.kathareel.config.Settings;
import java.sql.Connection;
import java.sql.SQLException;
import org.postgresql.ds.PGSimpleDataSource;

/** Runs work against PostgreSQL. Each piece of work is one transaction: all of it is saved, or none. */
public final class Database {

    private static final int MAX_CONNECTIONS = 10;
    private static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/kathareel";

    private final ConnectionPool pool;
    private final String url;

    public Database(String url, String user, String password) {
        PGSimpleDataSource postgres = new PGSimpleDataSource();
        postgres.setUrl(url);
        postgres.setUser(user);
        postgres.setPassword(password);
        this.pool = new ConnectionPool(postgres, MAX_CONNECTIONS);
        this.url = url;
    }

    public static Database connect(Settings settings) {
        return new Database(
                settings.find("KATHAREEL_DB_URL").orElse(DEFAULT_URL),
                settings.find("KATHAREEL_DB_USER").orElse(System.getProperty("user.name")),
                settings.find("KATHAREEL_DB_PASSWORD").orElse(""));
    }

    public <T> T inTransaction(Work<T> work) {
        Connection connection = open();
        boolean reusable = false;
        try {
            T result = work.run(connection);
            connection.commit();
            reusable = true;
            return result;
        } catch (SQLException e) {
            throw new DatabaseException("The database refused the request: " + e.getMessage(), e);
        } finally {
            if (reusable) {
                pool.giveBack(connection);
            } else {
                pool.discard(connection); // closing it undoes the unfinished work
            }
        }
    }

    /** Closes the idle connections. */
    public void close() {
        pool.close();
    }

    private Connection open() {
        try {
            return pool.take();
        } catch (SQLException e) {
            throw new DatabaseException("Could not open the database at " + url
                    + ". Check that Postgres.app is running. Details: " + e.getMessage(), e);
        }
    }

    /** Work that needs a connection and may fail with an SQL error. */
    @FunctionalInterface
    public interface Work<T> {
        T run(Connection connection) throws SQLException;
    }
}
