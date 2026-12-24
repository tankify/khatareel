package com.kathareel.database;

import com.kathareel.config.Settings;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.postgresql.ds.PGSimpleDataSource;

/** Runs work against PostgreSQL. Each piece of work is one transaction: all of it is saved, or none. */
public final class Database {

    private static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/kathareel";

    private final DataSource dataSource;
    private final String url;

    public Database(String url, String user, String password) {
        PGSimpleDataSource postgres = new PGSimpleDataSource();
        postgres.setUrl(url);
        postgres.setUser(user);
        postgres.setPassword(password);
        this.dataSource = postgres;
        this.url = url;
    }

    public static Database connect(Settings settings) {
        return new Database(
                settings.find("KATHAREEL_DB_URL").orElse(DEFAULT_URL),
                settings.find("KATHAREEL_DB_USER").orElse(System.getProperty("user.name")),
                settings.find("KATHAREEL_DB_PASSWORD").orElse(""));
    }

    public <T> T inTransaction(Work<T> work) {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatabaseException("The database refused the request: " + e.getMessage(), e);
        }
    }

    private Connection open() {
        try {
            return dataSource.getConnection();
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
