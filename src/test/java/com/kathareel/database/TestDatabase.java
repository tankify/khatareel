package com.kathareel.database;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Gives a test a real, empty PostgreSQL schema when KATHAREEL_TEST_DB_URL is set, and skips the test otherwise.
 * The schema is temporary, so your saved work is never touched.
 */
public final class TestDatabase {

    private static final String URL = System.getenv("KATHAREEL_TEST_DB_URL");
    private static final String USER = System.getProperty("user.name");

    private TestDatabase() {
    }

    public static void use(Consumer<Database> test) {
        assumeTrue(URL != null, "KATHAREEL_TEST_DB_URL is not set");
        String schema = "test_" + UUID.randomUUID().toString().replace("-", "");
        Database admin = new Database(URL, USER, "");
        execute(admin, "CREATE SCHEMA " + schema);
        try {
            Database database = new Database(URL + "?currentSchema=" + schema, USER, "");
            new SchemaMigrator(database).migrate();
            test.accept(database);
        } finally {
            execute(admin, "DROP SCHEMA " + schema + " CASCADE");
        }
    }

    private static void execute(Database database, String sql) {
        database.inTransaction(connection -> {
            try (var statement = connection.createStatement()) {
                return statement.execute(sql);
            }
        });
    }
}
