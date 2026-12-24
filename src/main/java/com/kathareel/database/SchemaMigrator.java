package com.kathareel.database;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Creates and updates the tables when the app starts, by running each file in resources/db once.
 * To change the tables, add a new file to the list. Never edit one that has already run.
 */
public final class SchemaMigrator {

    private static final System.Logger LOG = System.getLogger(SchemaMigrator.class.getName());
    private static final List<String> MIGRATIONS = List.of(
            "V1__create_story_tables.sql",
            "V2__create_episodes.sql",
            "V3__create_screenplays.sql",
            "V4__create_assets.sql",
            "V5__create_frames.sql",
            "V6__create_voices.sql",
            "V7__create_videos.sql",
            "V8__create_accounts.sql",
            "V9__create_jobs.sql",
            "V10__create_operations.sql",
            "V11__add_owners.sql",
            "V12__create_log_lines.sql",
            "V13__extend_eval_runs.sql");
    /** Any fixed number works. It stops two copies of the app from migrating at the same time. */
    private static final long LOCK_ID = 5_284_273L;

    private final Database database;

    public SchemaMigrator(Database database) {
        this.database = database;
    }

    public void migrate() {
        database.inTransaction(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("SELECT pg_advisory_xact_lock(" + LOCK_ID + ")");
                statement.execute("""
                        CREATE TABLE IF NOT EXISTS schema_migrations (
                            name   text PRIMARY KEY,
                            run_at timestamptz NOT NULL DEFAULT now()
                        )""");
                for (String name : MIGRATIONS) {
                    if (!hasRun(connection, name)) {
                        statement.execute(readFile(name));
                        recordRun(connection, name);
                        LOG.log(System.Logger.Level.INFO, "Updated the database with {0}", name);
                    }
                }
            }
            return null;
        });
    }

    private static boolean hasRun(Connection connection, String name) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT 1 FROM schema_migrations WHERE name = ?")) {
            query.setString(1, name);
            try (ResultSet row = query.executeQuery()) {
                return row.next();
            }
        }
    }

    private static void recordRun(Connection connection, String name) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO schema_migrations (name) VALUES (?)")) {
            insert.setString(1, name);
            insert.executeUpdate();
        }
    }

    private static String readFile(String name) {
        try (InputStream file = SchemaMigrator.class.getResourceAsStream("/db/" + name)) {
            if (file == null) {
                throw new IllegalStateException("Missing file resources/db/" + name);
            }
            return new String(file.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read resources/db/" + name, e);
        }
    }
}
