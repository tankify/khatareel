package com.kathareel.story.application;

import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.ScoredStory;
import com.kathareel.story.domain.Story;
import com.kathareel.story.domain.StoryBatch;
import java.util.List;

/** Use case: idea in, ranked and saved stories out. */
public final class CreateStories {

    private static final System.Logger LOG = System.getLogger(CreateStories.class.getName());
    private static final int STORY_COUNT = 3;

    private final StoryWriter writer;
    private final StoryJudge judge;
    private final StoryRepository repository;

    public CreateStories(StoryWriter writer, StoryJudge judge, StoryRepository repository) {
        this.writer = writer;
        this.judge = judge;
        this.repository = repository;
    }

    public StoryBatch from(Idea idea) {
        LOG.log(System.Logger.Level.INFO, "Writing {0} stories", STORY_COUNT);
        List<Story> stories = writer.write(idea, STORY_COUNT);

        LOG.log(System.Logger.Level.INFO, "Scoring {0} stories", stories.size());
        List<ScoredStory> scored = judge.score(idea, stories);

        StoryBatch batch = StoryBatch.rank(idea, scored);
        repository.save(batch);
        LOG.log(System.Logger.Level.INFO, "Saved batch {0}", batch.id());
        return batch;
    }
}
