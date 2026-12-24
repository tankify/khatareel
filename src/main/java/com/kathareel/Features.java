package com.kathareel;

import com.kathareel.account.AccountApi;
import com.kathareel.account.AccountGate;
import com.kathareel.account.Accounts;
import com.kathareel.asset.adapter.AssetApi;
import com.kathareel.asset.adapter.PostgresAssetRepository;
import com.kathareel.asset.adapter.ScreenplaySeriesScripts;
import com.kathareel.asset.application.AssetDesigner;
import com.kathareel.asset.application.AssetRepository;
import com.kathareel.asset.application.ChangeAsset;
import com.kathareel.asset.application.DesignAssets;
import com.kathareel.config.Settings;
import com.kathareel.database.Database;
import com.kathareel.episode.adapter.EpisodeApi;
import com.kathareel.episode.adapter.PostgresEpisodeRepository;
import com.kathareel.episode.adapter.StoryFeaturePickedStories;
import com.kathareel.episode.application.EditEpisode;
import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.episode.application.EpisodeWriter;
import com.kathareel.episode.application.WriteEpisodes;
import com.kathareel.episode.domain.SeriesFormat;
import com.kathareel.evaluation.EvalApi;
import com.kathareel.evaluation.EvalRepository;
import com.kathareel.evaluation.EvalSize;
import com.kathareel.evaluation.ListeningTest;
import com.kathareel.evaluation.RunEvals;
import com.kathareel.frame.adapter.FrameApi;
import com.kathareel.frame.adapter.PipelineEpisodeShots;
import com.kathareel.frame.adapter.PostgresFrameRepository;
import com.kathareel.frame.application.DrawFrames;
import com.kathareel.frame.application.FrameAgent;
import com.kathareel.frame.application.FramePlanner;
import com.kathareel.guard.GuardedTextModel;
import com.kathareel.guard.Tripwire;
import com.kathareel.job.JobApi;
import com.kathareel.job.JobHandler;
import com.kathareel.job.JobQueue;
import com.kathareel.modelgateway.adapter.TextModelFactory;
import com.kathareel.modelgateway.application.CircuitBreakers;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.Retry;
import com.kathareel.monitor.MonitorApi;
import com.kathareel.picture.adapter.ImageModelFactory;
import com.kathareel.picture.adapter.PictureApi;
import com.kathareel.picture.application.ImageModel;
import com.kathareel.production.adapter.PipelineProductionLine;
import com.kathareel.production.adapter.PipelineProductionLine.Repositories;
import com.kathareel.production.adapter.PipelineProductionLine.UseCases;
import com.kathareel.production.adapter.ProductionApi;
import com.kathareel.production.application.MakeEpisodeStep;
import com.kathareel.production.application.MakeSeries;
import com.kathareel.production.application.MakeStepForAll;
import com.kathareel.production.application.ProductionLine;
import com.kathareel.production.application.Step;
import com.kathareel.screenplay.adapter.EpisodeFeatureEpisodesToFilm;
import com.kathareel.screenplay.adapter.PostgresScreenplayRepository;
import com.kathareel.screenplay.adapter.ScreenplayApi;
import com.kathareel.screenplay.application.EditShot;
import com.kathareel.screenplay.application.ScreenplayRepository;
import com.kathareel.screenplay.application.ScreenplayWriter;
import com.kathareel.screenplay.application.WriteScreenplay;
import com.kathareel.story.adapter.PostgresStoryRepository;
import com.kathareel.story.adapter.StoryApi;
import com.kathareel.story.application.CreateStories;
import com.kathareel.story.application.SelectStory;
import com.kathareel.story.application.StoryJudge;
import com.kathareel.story.application.StoryRepository;
import com.kathareel.story.application.StoryWriter;
import com.kathareel.tool.FileCache;
import com.kathareel.tool.FileStore;
import com.kathareel.tool.FolderFileStore;
import com.kathareel.video.adapter.PipelineEpisodesToCut;
import com.kathareel.video.adapter.PostgresVideoRepository;
import com.kathareel.video.adapter.VideoApi;
import com.kathareel.video.adapter.VideoMakerFactory;
import com.kathareel.video.application.EpisodeCreator;
import com.kathareel.video.application.VideoCutter;
import com.kathareel.voice.adapter.PipelineEpisodeLines;
import com.kathareel.voice.adapter.PostgresVoiceRepository;
import com.kathareel.voice.adapter.SpeechModelFactory;
import com.kathareel.voice.adapter.VoiceApi;
import com.kathareel.voice.application.RecordVoices;
import com.kathareel.voice.application.VoiceAgent;
import com.kathareel.voice.domain.VoiceLibrary;
import com.kathareel.web.Gate;
import com.kathareel.web.WebFeature;
import java.nio.file.Path;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;

/** The only place where agents, use cases and adapters are connected. Read it to see how the app fits together. */
final class Features {

    private static final String DEFAULT_LANGUAGE = "English";
    private static final String DEFAULT_ART_STYLE = "Colourful 2D cartoon for children, clean bold outlines, "
            + "flat colours with soft shading, warm light.";
    private static final String DEFAULT_STARTING_PASSWORD = "123456";
    /** So that voices or screenplays do not wait for a long row of pictures. Pictures still come one at a time. */
    private static final String DEFAULT_WORKERS = "3";
    /** Nobody waits for evals, so they are patient with a busy model. */
    private static final int EVAL_ATTEMPTS = 3;
    private static final Duration EVAL_WAIT = Duration.ofMinutes(1);
    private static final Duration KEEP_UNUSED_CLIPS = Duration.ofDays(30);

    private final Settings settings;
    private final Monitoring monitoring;

    private final FileStore pictures;
    private final FileStore sounds;
    private final FileStore videos;

    private final StoryRepository stories;
    private final EpisodeRepository episodes;
    private final ScreenplayRepository screenplays;
    private final AssetRepository assets;
    private final EvalRepository evals;

    private final StoryWriter storyWriter;
    private final StoryJudge storyJudge;
    private final EpisodeWriter episodeWriter;
    private final ScreenplayWriter screenplayWriter;

    private final WriteEpisodes writeEpisodes;
    private final WriteScreenplay writeScreenplay;
    private final DesignAssets designAssets;
    private final ChangeAsset changeAsset;
    private final DrawFrames drawFrames;
    private final RecordVoices recordVoices;
    private final EpisodeCreator episodeCreator;

    private final ProductionLine productionLine;
    private final JobQueue jobs;
    private final Accounts accounts;
    private final Gate gate;

    Features(Settings settings, Database database, Path dataFolder, Monitoring monitoring) {
        this.settings = settings;
        this.monitoring = monitoring;
        CircuitBreakers breakers = monitoring.breakers();
        JsonModel textModel = new JsonModel(new GuardedTextModel(TextModelFactory.create(settings, breakers)));
        ImageModel imageModel = ImageModelFactory.create(settings, breakers);
        SeriesFormat format = SeriesFormat.shortSeries(
                settings.find("KATHAREEL_LANGUAGE").orElse(DEFAULT_LANGUAGE));
        String artStyle = settings.find("KATHAREEL_ART_STYLE").orElse(DEFAULT_ART_STYLE);

        pictures = new FolderFileStore(dataFolder.resolve("pictures"), "png");
        sounds = new FolderFileStore(dataFolder.resolve("sounds"), "wav");
        videos = new FolderFileStore(dataFolder.resolve("videos"), "mp4");
        FileCache clips = new FileCache(dataFolder.resolve("cache/clips"), "mkv");
        clips.removeUnusedSince(KEEP_UNUSED_CLIPS);

        stories = new PostgresStoryRepository(database);
        episodes = new PostgresEpisodeRepository(database);
        screenplays = new PostgresScreenplayRepository(database);
        assets = new PostgresAssetRepository(database);
        evals = new EvalRepository(database);

        storyWriter = new StoryWriter(textModel);
        storyJudge = new StoryJudge(textModel);
        episodeWriter = new EpisodeWriter(textModel, format);
        screenplayWriter = new ScreenplayWriter(textModel, format.secondsPerEpisode(), format.language());
        AssetDesigner designer = new AssetDesigner(textModel, imageModel, artStyle);
        FrameAgent frameAgent = new FrameAgent(new FramePlanner(artStyle), imageModel, pictures);
        VoiceAgent voiceAgent = new VoiceAgent(VoiceLibrary.forLanguage(format.language()),
                SpeechModelFactory.create(settings, breakers, dataFolder), sounds);

        writeEpisodes = new WriteEpisodes(new StoryFeaturePickedStories(stories), episodeWriter, episodes);
        writeScreenplay = new WriteScreenplay(
                new EpisodeFeatureEpisodesToFilm(episodes), screenplayWriter, screenplays);
        designAssets = new DesignAssets(new ScreenplaySeriesScripts(episodes, screenplays), designer, assets);
        changeAsset = new ChangeAsset(assets, designer, pictures);
        drawFrames = new DrawFrames(new PipelineEpisodeShots(episodes, screenplays, assets), frameAgent,
                new PostgresFrameRepository(database));
        recordVoices = new RecordVoices(new PipelineEpisodeLines(episodes, screenplays, assets), voiceAgent,
                new PostgresVoiceRepository(database));
        episodeCreator = new EpisodeCreator(
                new PipelineEpisodesToCut(episodes, screenplays, drawFrames, recordVoices), new VideoCutter(),
                VideoMakerFactory.create(settings, pictures, sounds, clips), videos,
                new PostgresVideoRepository(database));

        productionLine = new PipelineProductionLine(
                new Repositories(stories, episodes, screenplays, assets),
                new UseCases(writeEpisodes, writeScreenplay, designAssets, changeAsset, drawFrames, recordVoices,
                        episodeCreator));
        jobs = createJobs(database, textModel);
        accounts = new Accounts(database, InstantSource.system());
        accounts.createFirstUsers(settings.find("KATHAREEL_STARTING_PASSWORD").orElse(DEFAULT_STARTING_PASSWORD));
        gate = new AccountGate(accounts, database, new Tripwire(InstantSource.system(), (person, event) ->
                monitoring.alerts().raise("Guardrail stopped " + person, event)), InstantSource.system());
    }

    CreateStories createStories() {
        return new CreateStories(storyWriter, storyJudge, stories);
    }

    Gate gate() {
        return gate;
    }

    void signEveryoneOut() {
        accounts.signEveryoneOut();
    }

    JobQueue jobs() {
        return jobs;
    }

    List<WebFeature> forTheWeb() {
        return List.of(
                new StoryApi(createStories(), new SelectStory(stories), stories),
                new EpisodeApi(writeEpisodes, new EditEpisode(episodes), episodes),
                new ScreenplayApi(writeScreenplay, new EditShot(screenplays), screenplays),
                new AssetApi(designAssets, changeAsset, assets),
                new FrameApi(drawFrames),
                new PictureApi(pictures),
                new VoiceApi(recordVoices, sounds),
                new VideoApi(episodeCreator, videos),
                new ProductionApi(productionLine, jobs),
                new JobApi(jobs),
                new AccountApi(accounts),
                new EvalApi(jobs, evals),
                new MonitorApi(monitoring.health(), monitoring.metrics(), monitoring.alerts(), monitoring.spans(),
                        monitoring.logs()));
    }

    private JobQueue createJobs(Database database, JsonModel textModel) {
        RunEvals.Agents agents = new RunEvals.Agents(settings.require("KATHAREEL_PROVIDER"), storyWriter, storyJudge,
                episodeWriter, screenplayWriter, new ListeningTest(textModel));
        int workers = Integer.parseInt(settings.find("KATHAREEL_WORKERS").orElse(DEFAULT_WORKERS));
        List<JobHandler> handlers = new ArrayList<>(List.of(new MakeSeries(productionLine)));
        for (EvalSize size : EvalSize.values()) {
            handlers.add(new RunEvals(size, agents, evals, new Retry(EVAL_ATTEMPTS, EVAL_WAIT)));
        }
        for (Step step : Step.values()) {
            handlers.add(new MakeStepForAll(step, productionLine));
            handlers.add(new MakeEpisodeStep(step, productionLine));
        }
        return new JobQueue(database, handlers, workers,
                job -> monitoring.alerts().raise(job.title() + " failed", job.error()));
    }
}
