package com.kathareel.episode.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.config.Settings;
import com.kathareel.database.TestDatabase;
import com.kathareel.episode.application.EditEpisode;
import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.episode.application.EpisodeWriter;
import com.kathareel.episode.application.WriteEpisodes;
import com.kathareel.episode.domain.Episode;
import com.kathareel.episode.domain.EpisodePlan;
import com.kathareel.episode.domain.SeriesFormat;
import com.kathareel.modelgateway.adapter.TextModelFactory;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.story.adapter.PostgresStoryRepository;
import com.kathareel.story.application.StoryRepository;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.Score;
import com.kathareel.story.domain.ScoredStory;
import com.kathareel.story.domain.Story;
import com.kathareel.story.domain.StoryBatch;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Functional test: from a saved story to saved episodes, with the real database code and the sample model. */
class EpisodeFlowTest {

    @Test
    void writesEditsAndRewritesTheEpisodesOfThePickedStory() {
        TestDatabase.use(database -> {
            StoryRepository stories = new PostgresStoryRepository(database);
            EpisodeRepository episodes = new PostgresEpisodeRepository(database);
            WriteEpisodes writeEpisodes = writeEpisodes(stories, episodes);
            StoryBatch batch = savedBatch(stories);
            UUID storyId = batch.stories().get(0).story().id();

            assertThrows(IllegalArgumentException.class, () -> writeEpisodes.forBatch(batch.id()));
            stories.save(batch.select(storyId));

            EpisodePlan written = writeEpisodes.forBatch(batch.id());
            assertEquals(written, episodes.findByStory(storyId).orElseThrow());

            Episode first = written.episodes().get(0);
            EpisodePlan edited = new EditEpisode(episodes)
                    .edit(storyId, first.id(), "My title", "My summary", "My cliffhanger");
            assertEquals(edited, episodes.findByStory(storyId).orElseThrow());
            assertEquals(first.id(), edited.episodes().get(0).id());

            EpisodePlan rewritten = writeEpisodes.forBatch(batch.id());
            assertEquals(rewritten, episodes.findByStory(storyId).orElseThrow());
            assertFalse(rewritten.episodes().get(0).id().equals(first.id()));
            assertTrue(episodes.findByStory(UUID.randomUUID()).isEmpty());
        });
    }

    private static WriteEpisodes writeEpisodes(StoryRepository stories, EpisodeRepository episodes) {
        JsonModel model = new JsonModel(TextModelFactory.create(new Settings(Map.of("KATHAREEL_PROVIDER", "sample"))));
        return new WriteEpisodes(new StoryFeaturePickedStories(stories),
                new EpisodeWriter(model, SeriesFormat.shortSeries("English")), episodes);
    }

    private static StoryBatch savedBatch(StoryRepository stories) {
        Idea idea = Idea.of("A boy asks for cricket tips");
        Story story = Story.writtenFor(idea, "The Tip", "logline", "body");
        StoryBatch batch = StoryBatch.rank(idea, List.of(new ScoredStory(story, new Score(8, 8, 8, true, "good"))));
        stories.save(batch);
        return batch;
    }
}
