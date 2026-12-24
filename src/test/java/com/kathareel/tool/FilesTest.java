package com.kathareel.tool;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class FilesTest {

    @Test
    void theStoreServesOnlyItsOwnFiles() throws IOException {
        FileStore store = new FolderFileStore(Files.createTempDirectory("store"), "png");

        String name = store.save(new byte[] {1, 2});

        assertArrayEquals(new byte[] {1, 2}, Files.readAllBytes(store.locate(name)));
        assertThrows(IllegalArgumentException.class, () -> store.locate("../.env"));
        assertThrows(IllegalArgumentException.class, () -> store.locate(name.replace("png", "wav")));
    }

    @Test
    void theCacheMakesEachFileOnceAndNeverKeepsAFailure() throws IOException {
        Path folder = Files.createTempDirectory("cache");
        FileCache cache = new FileCache(folder, "txt");
        AtomicInteger made = new AtomicInteger();

        assertThrows(IllegalStateException.class, () -> cache.get("key", file -> {
            write(file, "half");
            throw new IllegalStateException("stopped");
        }));
        for (int i = 0; i < 2; i++) {
            Path file = cache.get("key", path -> write(path, "text " + made.incrementAndGet()));
            assertEquals("text 1", Files.readString(file));
        }

        cache.removeUnusedSince(Duration.ofDays(1));
        assertEquals(1, folder.toFile().list().length);
        cache.removeUnusedSince(Duration.ofSeconds(-5));
        assertEquals(0, folder.toFile().list().length);
    }

    @Test
    void aToolThatTakesTooLongIsStopped() {
        CommandLineTool sleep = new CommandLineTool(Path.of("/bin/sleep"), Duration.ofMillis(200));

        ToolException e = assertThrows(ToolException.class, () -> sleep.run(List.of("30")));

        assertFalse(e.getMessage().contains("failed"));
    }

    private static void write(Path file, String text) {
        try {
            Files.writeString(file, text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
