package com.kathareel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Fails the build when a layer imports something it must not know about. */
class ArchitectureTest {

    private static final Path SOURCE = Path.of("src/main/java");

    @Test
    void domainImportsOnlyTheJdkAndOtherDomainClasses() throws IOException {
        assertNoImports("domain", name -> !name.startsWith("java.") && !name.contains(".domain."));
    }

    @Test
    void applicationNeverImportsAnAdapter() throws IOException {
        assertNoImports("application", name -> name.contains(".adapter."));
    }

    /** The shared picture tool, then the features in pipeline order. Each may use only the ones before it. */
    private static final List<String> FEATURES = List.of("picture", "story", "episode", "screenplay", "asset",
            "frame", "voice", "video", "production");

    @Test
    void featuresUseOnlyEarlierFeaturesAndOnlyTheirApplicationLayer() throws IOException {
        for (String feature : FEATURES) {
            List<String> earlier = FEATURES.subList(0, FEATURES.indexOf(feature));
            for (String layer : List.of("domain", "application", "adapter")) {
                if (!Files.isDirectory(SOURCE.resolve("com/kathareel").resolve(feature).resolve(layer))) {
                    continue;
                }
                assertNoImports(feature + "/" + layer, name -> FEATURES.stream()
                        .filter(other -> !other.equals(feature) && name.startsWith("com.kathareel." + other + "."))
                        .anyMatch(other -> !earlier.contains(other) || !name.contains(".application.")));
            }
        }
    }

    private static void assertNoImports(String layer, Predicate<String> forbidden) throws IOException {
        List<Path> files;
        try (Stream<Path> all = Files.walk(SOURCE)) {
            files = all.filter(file -> file.toString().endsWith(".java"))
                    .filter(file -> file.getParent().endsWith(layer))
                    .toList();
        }
        assertFalse(files.isEmpty(), "No files found in layer " + layer);

        List<String> problems = new ArrayList<>();
        for (Path file : files) {
            for (String line : Files.readAllLines(file)) {
                String name = line.replace("import static ", "").replace("import ", "");
                if (line.startsWith("import ") && forbidden.test(name)) {
                    problems.add(file.getFileName() + " -> " + name);
                }
            }
        }
        assertEquals(List.of(), problems);
    }
}
