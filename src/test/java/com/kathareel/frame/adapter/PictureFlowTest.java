package com.kathareel.frame.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.SampleModels;
import com.kathareel.asset.adapter.PostgresAssetRepository;
import com.kathareel.asset.adapter.ScreenplaySeriesScripts;
import com.kathareel.asset.application.AssetDesigner;
import com.kathareel.asset.application.AssetRepository;
import com.kathareel.asset.application.ChangeAsset;
import com.kathareel.asset.application.DesignAssets;
import com.kathareel.asset.domain.Asset;
import com.kathareel.database.Database;
import com.kathareel.database.TestDatabase;
import com.kathareel.episode.adapter.PostgresEpisodeRepository;
import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.episode.domain.Episode;
import com.kathareel.episode.domain.EpisodePlan;
import com.kathareel.frame.application.DrawFrames;
import com.kathareel.frame.application.DrawFrames.FrameStatus;
import com.kathareel.frame.application.FrameAgent;
import com.kathareel.frame.application.FramePlanner;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.tool.FolderFileStore;
import com.kathareel.picture.application.ImageModel;
import com.kathareel.tool.FileStore;
import com.kathareel.screenplay.adapter.EpisodeFeatureEpisodesToFilm;
import com.kathareel.screenplay.adapter.PostgresScreenplayRepository;
import com.kathareel.screenplay.application.ScreenplayRepository;
import com.kathareel.screenplay.application.ScreenplayWriter;
import com.kathareel.screenplay.application.WriteScreenplay;
import com.kathareel.screenplay.domain.Shot;
import com.kathareel.story.adapter.PostgresStoryRepository;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.Score;
import com.kathareel.story.domain.ScoredStory;
import com.kathareel.story.domain.Story;
import com.kathareel.story.domain.StoryBatch;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Functional test: from a saved screenplay to locked assets and pictures of shots, with the real database code. */
class PictureFlowTest {

    @Test
    void designsLocksAndDrawsAndNoticesChanges() {
        TestDatabase.use(database -> {
            App app = new App(database);
            UUID storyId = app.plan.storyId();
            UUID episodeId = app.plan.episodes().get(0).id();
            assertThrows(IllegalArgumentException.class, () -> app.designAssets.forStory(storyId));
            app.writeScreenplay.forEpisode(episodeId);

            List<Asset> assets = app.designAssets.forStory(storyId).assets();
            assertEquals(assets, app.assets.findByStory(storyId).assets());
            Shot shot = app.shots(episodeId).get(0);
            assertThrows(IllegalArgumentException.class, () -> app.drawFrames.draw(episodeId, shot.id()));

            assets.forEach(asset -> app.drawAndLock(asset.id()));
            app.shots(episodeId).forEach(each -> app.drawFrames.draw(episodeId, each.id()));
            List<FrameStatus> frames = app.drawFrames.ofEpisode(episodeId);
            assertEquals(app.shots(episodeId).size(), frames.size());
            assertTrue(frames.stream().allMatch(FrameStatus::current));

            // A new look for the boy makes his old pictures out of date, until they are drawn again.
            Asset boy = assets.get(0);
            app.changeAsset.edit(boy.id(), "the boy in the red cap", "Red cap");
            assertFalse(app.drawFrames.ofEpisode(episodeId).get(0).current());
            app.drawAndLock(boy.id());
            assertFalse(app.drawFrames.ofEpisode(episodeId).get(0).current());
            assertTrue(app.drawFrames.draw(episodeId, shot.id()).current());
            assertTrue(app.drawFrames.ofEpisode(episodeId).get(0).current());

            // Finding assets again keeps the approved look. A new screenplay starts without pictures.
            assertEquals(2, app.designAssets.forStory(storyId).assets().get(0).current().number());
            app.writeScreenplay.forEpisode(episodeId);
            assertTrue(app.drawFrames.ofEpisode(episodeId).isEmpty());
        });
    }

    /** The parts of the app this test needs, on a temporary database and folder. */
    private static final class App {

        final EpisodePlan plan;
        final AssetRepository assets;
        final ScreenplayRepository screenplays;
        final WriteScreenplay writeScreenplay;
        final DesignAssets designAssets;
        final ChangeAsset changeAsset;
        final DrawFrames drawFrames;

        App(Database database) {
            EpisodeRepository episodes = new PostgresEpisodeRepository(database);
            plan = savedPlan(database, episodes);
            assets = new PostgresAssetRepository(database);
            screenplays = new PostgresScreenplayRepository(database);
            JsonModel textModel = SampleModels.text();
            ImageModel imageModel = SampleModels.image();
            FileStore pictures = temporaryStore();
            AssetDesigner designer = new AssetDesigner(textModel, imageModel, "Test style.");
            writeScreenplay = new WriteScreenplay(new EpisodeFeatureEpisodesToFilm(episodes),
                    new ScreenplayWriter(textModel, 60, "English"), screenplays);
            designAssets = new DesignAssets(new ScreenplaySeriesScripts(episodes, screenplays), designer, assets);
            changeAsset = new ChangeAsset(assets, designer, pictures);
            drawFrames = new DrawFrames(new PipelineEpisodeShots(episodes, screenplays, assets),
                    new FrameAgent(new FramePlanner("Test style."), imageModel, pictures),
                    new PostgresFrameRepository(database));
        }

        void drawAndLock(UUID assetId) {
            changeAsset.draw(assetId);
            changeAsset.lock(assetId);
        }

        List<Shot> shots(UUID episodeId) {
            return screenplays.findByEpisode(episodeId).orElseThrow().scenes().stream()
                    .flatMap(scene -> scene.shots().stream())
                    .toList();
        }

        private static FileStore temporaryStore() {
            try {
                return new FolderFileStore(Files.createTempDirectory("kathareel-pictures"), "png");
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        private static EpisodePlan savedPlan(Database database, EpisodeRepository episodes) {
            Idea idea = Idea.of("A boy asks for cricket tips");
            Story story = Story.writtenFor(idea, "The Tip", "logline", "body");
            new PostgresStoryRepository(database).save(StoryBatch.rank(idea,
                    List.of(new ScoredStory(story, new Score(8, 8, 8, true, "good")))));
            EpisodePlan plan = new EpisodePlan(story.id(), List.of(Episode.create(1, "One", "Summary", "")));
            episodes.save(plan);
            return plan;
        }
    }
}
