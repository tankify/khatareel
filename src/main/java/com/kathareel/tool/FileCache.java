package com.kathareel.tool;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Keeps files that can be made again but take time, such as parts of a video. The key describes everything the file
 * depends on, so a change always leads to a new file and nothing here can be out of date.
 */
public final class FileCache {

    private final Path folder;
    private final String extension;

    public FileCache(Path folder, String extension) {
        this.folder = folder.toAbsolutePath();
        this.extension = extension;
    }

    public static String hash(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java has SHA-256", e);
        }
    }

    /**
     * Returns the file for this key, and makes it first if it is not there.
     *
     * @param make writes the file at the path it is given
     */
    public Path get(String key, Consumer<Path> make) {
        Path file = folder.resolve(hash(key) + "." + extension);
        try {
            if (Files.exists(file)) {
                Files.setLastModifiedTime(file, FileTime.from(Instant.now())); // keeps files that are still in use
                return file;
            }
            Files.createDirectories(folder);
            Path unfinished = folder.resolve("making-" + UUID.randomUUID() + "." + extension);
            try {
                make.accept(unfinished);
                // The real name appears only now, so nobody can ever read half a file.
                return Files.move(unfinished, file, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(unfinished);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not use the cache in " + folder, e);
        }
    }

    /** Frees disk space. Anything removed is simply made again when it is needed. */
    public void removeUnusedSince(Duration age) {
        if (!Files.isDirectory(folder)) {
            return;
        }
        Instant limit = Instant.now().minus(age);
        try (Stream<Path> files = Files.list(folder)) {
            List<Path> all = files.filter(file -> file.toString().endsWith("." + extension)).toList();
            for (Path file : all) {
                if (Files.getLastModifiedTime(file).toInstant().isBefore(limit)) {
                    Files.deleteIfExists(file);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not clean the cache in " + folder, e);
        }
    }
}
