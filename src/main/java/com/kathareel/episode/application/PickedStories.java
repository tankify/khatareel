package com.kathareel.episode.application;

import com.kathareel.episode.domain.PickedStory;
import java.util.Optional;
import java.util.UUID;

/** What this feature needs from the story feature. */
public interface PickedStories {

    /** The story picked in this batch, or empty if the batch is unknown or nothing is picked. */
    Optional<PickedStory> findInBatch(UUID batchId);
}
