package com.kathareel.story.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kathareel.story.application.StoryRepository;
import com.kathareel.story.domain.StoryBatch;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Saves each batch as one readable JSON file. */
public final class JsonFileStoryRepository implements StoryRepository {

    private final ObjectMapper json = new ObjectMapper();
    private final Path folder;

    public JsonFileStoryRepository(Path folder) {
        this.folder = folder;
    }

    @Override
    public void save(StoryBatch batch) {
        Path file = folder.resolve(batch.id() + ".json");
        try {
            Files.createDirectories(folder);
            json.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), batch);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save stories to " + file, e);
        }
    }
}
