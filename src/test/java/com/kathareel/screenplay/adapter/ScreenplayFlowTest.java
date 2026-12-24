package com.kathareel.screenplay.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.config.Settings;
import com.kathareel.database.Database;
import com.kathareel.database.TestDatabase;
import com.kathareel.episode.adapter.PostgresEpisodeRepository;
import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.episode.domain.Episode;
import com.kathareel.episode.domain.EpisodePlan;
import com.kathareel.modelgateway.adapter.TextModelFactory;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.screenplay.application.EditShot;
import com.kathareel.screenplay.application.ScreenplayRepository;
import com.kathareel.screenplay.application.ScreenplayWriter;
import com.kathareel.screenplay.application.WriteScreenplay;
import com.kathareel.screenplay.domain.Screenplay;
import com.kathareel.screenplay.domain.Shot;
import com.kathareel.story.adapter.PostgresStoryRepository;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.Score;
import com.kathareel.story.domain.ScoredStory;
import com.kathareel.story.domain.Story;
import com.kathareel.story.domain.StoryBatch;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Functional test: from saved episodes to saved shots, with the real database code and the sample model. */
class ScreenplayFlowTest {

    @Test
    void writesAndEditsOneEpisodeWithoutTouchingTheOther() {
        TestDatabase.use(database -> {
            EpisodeRepository episodes = new PostgresEpisodeRepository(database);
            ScreenplayRepository screenplays = new PostgresScreenplayRepository(database);
            WriteScreenplay writeScreenplay = writeScreenplay(episodes, screenplays);
            EpisodePlan plan = savedPlan(database, episodes);
            UUID first = plan.episodes().get(0).id();
            UUID second = plan.episodes().get(1).id();

            Screenplay kept = writeScreenplay.forEpisode(second);
            Screenplay written = writeScreenplay.forEpisode(first);
            assertEquals(written, screenplays.findByEpisode(first).orElseThrow());
            assertTrue(written.totalSeconds() >= 50 && written.totalSeconds() <= 70);

            Shot shot = written.scenes().get(1).shots().get(0);
            Screenplay edited = new EditShot(screenplays).edit(first, shot.id(),
                    new EditShot.Change("He runs", "Yuvraj", "Wait for me!", "Excited", 6));
            assertEquals(edited, screenplays.findByEpisode(first).orElseThrow());
            assertEquals(6, edited.findShot(shot.id()).orElseThrow().seconds());

            writeScreenplay.forEpisode(first);
            assertEquals(kept, screenplays.findByEpisode(second).orElseThrow());
        });
    }

    @Test
    void aNewOutlineRemovesOldScreenplays() {
        TestDatabase.use(database -> {
            EpisodeRepository episodes = new PostgresEpisodeRepository(database);
            ScreenplayRepository screenplays = new PostgresScreenplayRepository(database);
            EpisodePlan plan = savedPlan(database, episodes);
            UUID first = plan.episodes().get(0).id();
            writeScreenplay(episodes, screenplays).forEpisode(first);

            episodes.save(new EpisodePlan(plan.storyId(), List.of(Episode.create(1, "New", "Summary", ""))));

            assertTrue(screenplays.findByEpisode(first).isEmpty());
            assertThrows(IllegalArgumentException.class,
                    () -> writeScreenplay(episodes, screenplays).forEpisode(first));
        });
    }

    private static WriteScreenplay writeScreenplay(EpisodeRepository episodes, ScreenplayRepository screenplays) {
        JsonModel model = new JsonModel(TextModelFactory.create(new Settings(Map.of("KATHAREEL_PROVIDER", "sample"))));
        return new WriteScreenplay(new EpisodeFeatureEpisodesToFilm(episodes),
                new ScreenplayWriter(model, 60, "English"), screenplays);
    }

    private static EpisodePlan savedPlan(Database database, EpisodeRepository episodes) {
        Idea idea = Idea.of("A boy asks for cricket tips");
        Story story = Story.writtenFor(idea, "The Tip", "logline", "body");
        new PostgresStoryRepository(database).save(StoryBatch.rank(idea,
                List.of(new ScoredStory(story, new Score(8, 8, 8, true, "good")))));
        EpisodePlan plan = new EpisodePlan(story.id(), List.of(
                Episode.create(1, "One", "Summary", "What now?"), Episode.create(2, "Two", "Summary", "")));
        episodes.save(plan);
        return plan;
    }
}
