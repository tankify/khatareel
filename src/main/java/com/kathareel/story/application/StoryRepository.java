package com.kathareel.story.application;

import com.kathareel.story.domain.StoryBatch;

/** Where story batches are kept. Files today, a database later. */
public interface StoryRepository {

    void save(StoryBatch batch);
}
