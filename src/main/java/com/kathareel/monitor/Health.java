package com.kathareel.monitor;

import com.kathareel.database.Database;
import com.kathareel.modelgateway.application.CircuitBreaker.State;
import com.kathareel.modelgateway.application.CircuitBreakers;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Checks everything the app needs to work. */
public final class Health {

    private static final long MIN_FREE_GIGABYTES = 5;
    private static final long GIGABYTE = 1_000_000_000L;

    private final Database database;
    private final Path dataFolder;
    private final CircuitBreakers breakers;

    public Health(Database database, Path dataFolder, CircuitBreakers breakers) {
        this.database = database;
        this.dataFolder = dataFolder;
        this.breakers = breakers;
    }

    public List<Check> checks() {
        List<Check> checks = new ArrayList<>();
        checks.add(check("Database", true, this::databaseAnswers));
        checks.add(check("Disk space", true, this::diskHasSpace));
        breakers.all().forEach(breaker -> checks.add(new Check(breaker.service(), false,
                breaker.state() != State.OPEN, breaker.state() == State.OPEN ? "Resting after failures" : "Ready")));
        return checks;
    }

    /** Can the app do its work? A resting model does not count, because the rest of the app still works. */
    public static boolean isReady(List<Check> checks) {
        return checks.stream().filter(Check::needed).allMatch(Check::healthy);
    }

    private String databaseAnswers() {
        return database.inTransaction(connection -> {
            try (var statement = connection.createStatement()) {
                statement.execute("SELECT 1");
                return "Answers";
            }
        });
    }

    private String diskHasSpace() {
        try {
            Files.createDirectories(dataFolder);
            long free = Files.getFileStore(dataFolder).getUsableSpace() / GIGABYTE;
            if (free < MIN_FREE_GIGABYTES) {
                throw new IllegalStateException("Only " + free + " GB left");
            }
            return free + " GB free";
        } catch (IOException e) {
            throw new IllegalStateException("The data folder cannot be used: " + e.getMessage(), e);
        }
    }

    private static Check check(String name, boolean needed, Supplier<String> work) {
        try {
            return new Check(name, needed, true, work.get());
        } catch (RuntimeException e) {
            return new Check(name, needed, false, String.valueOf(e.getMessage()));
        }
    }

    /** @param needed true if the app cannot work without it */
    public record Check(String name, boolean needed, boolean healthy, String details) {
    }
}
