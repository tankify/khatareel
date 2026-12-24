package com.kathareel.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Reads settings from environment variables first, then from the .env file. */
public final class Settings {

    private final Map<String, String> values;

    public Settings(Map<String, String> values) {
        this.values = Map.copyOf(values);
    }

    public static Settings load(Path envFile) {
        Map<String, String> values = new HashMap<>();
        if (Files.exists(envFile)) {
            values.putAll(readEnvFile(envFile));
        }
        values.putAll(System.getenv());
        return new Settings(values);
    }

    public Optional<String> find(String name) {
        return Optional.ofNullable(values.get(name)).map(String::trim).filter(value -> !value.isEmpty());
    }

    public String require(String name) {
        return find(name).orElseThrow(() ->
                new IllegalArgumentException("Setting " + name + " is missing. Add it to the .env file."));
    }

    private static Map<String, String> readEnvFile(Path envFile) {
        Map<String, String> values = new HashMap<>();
        try {
            for (String line : Files.readAllLines(envFile)) {
                int equals = line.indexOf('=');
                if (equals > 0 && !line.startsWith("#")) {
                    values.put(line.substring(0, equals).trim(), line.substring(equals + 1).trim());
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + envFile, e);
        }
        return values;
    }
}
