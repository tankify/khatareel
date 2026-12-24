package com.kathareel.story.application;

import com.kathareel.story.domain.StoryBatch;
import java.util.UUID;

/** Use case: the creator picks the story to turn into episodes. */
public final class SelectStory {

    private static final System.Logger LOG = System.getLogger(SelectStory.class.getName());

    private final StoryRepository repository;

    public SelectStory(StoryRepository repository) {
        this.repository = repository;
    }

    public StoryBatch select(UUID batchId, UUID storyId) {
        StoryBatch batch = repository.find(batchId)
                .orElseThrow(() -> new IllegalArgumentException("Story batch " + batchId + " was not found."));
        StoryBatch updated = batch.select(storyId);
        repository.save(updated);
        LOG.log(System.Logger.Level.INFO, "Picked story {0}", storyId);
        return updated;
    }
}
