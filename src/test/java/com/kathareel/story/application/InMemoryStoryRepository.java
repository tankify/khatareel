package com.kathareel.story.application;

import com.kathareel.story.domain.StoryBatch;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Stands in for the database, so most tests are fast and need nothing installed. */
public final class InMemoryStoryRepository implements StoryRepository {

    private final Map<UUID, StoryBatch> batches = new LinkedHashMap<>();

    @Override
    public synchronized void save(StoryBatch batch) {
        batches.put(batch.id(), batch);
    }

    @Override
    public synchronized Optional<StoryBatch> find(UUID batchId) {
        return Optional.ofNullable(batches.get(batchId));
    }

    @Override
    public synchronized List<StoryBatch> findRecent(UUID ownerId, int limit) {
        return batches.values().stream()
                .filter(batch -> Objects.equals(batch.idea().ownerId(), ownerId))
                .toList().reversed().stream().limit(limit).toList();
    }
}
