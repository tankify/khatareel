package com.kathareel.story.application;

import com.kathareel.story.domain.StoryBatch;
import java.util.Optional;
import java.util.UUID;

/** Where story batches are kept. Files today, a database later. */
public interface StoryRepository {

    /** Adds the batch, or replaces the saved one with the same ID. */
    void save(StoryBatch batch);

    Optional<StoryBatch> find(UUID batchId);
}
