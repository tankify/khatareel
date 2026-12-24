package com.kathareel.episode.adapter;

import com.kathareel.episode.application.PickedStories;
import com.kathareel.episode.domain.PickedStory;
import com.kathareel.story.application.StoryRepository;
import java.util.Optional;
import java.util.UUID;

/** Gets the picked story from the story feature. This is the only link between the two features. */
public final class StoryFeaturePickedStories implements PickedStories {

    private final StoryRepository stories;

    public StoryFeaturePickedStories(StoryRepository stories) {
        this.stories = stories;
    }

    @Override
    public Optional<PickedStory> findInBatch(UUID batchId) {
        return stories.find(batchId)
                .flatMap(batch -> batch.selectedStory())
                .map(story -> new PickedStory(story.id(), story.title(), story.logline(), story.body()));
    }
}
