package com.kathareel.story.application;

import com.kathareel.story.domain.StoryBatch;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Where story batches are kept. */
public interface StoryRepository {

    /** Adds a new batch. For a batch that is already saved, updates which story is picked. */
    void save(StoryBatch batch);

    Optional<StoryBatch> find(UUID batchId);

    /** The latest batches of one person, newest first. */
    List<StoryBatch> findRecent(UUID ownerId, int limit);
}
