package com.kathareel;

import com.kathareel.config.Settings;
import com.kathareel.config.Trace;
import com.kathareel.database.Database;
import com.kathareel.database.SchemaMigrator;
import com.kathareel.episode.adapter.EpisodeApi;
import com.kathareel.episode.adapter.PostgresEpisodeRepository;
import com.kathareel.episode.adapter.StoryFeaturePickedStories;
import com.kathareel.episode.application.EditEpisode;
import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.episode.application.EpisodeWriter;
import com.kathareel.episode.application.WriteEpisodes;
import com.kathareel.episode.domain.SeriesFormat;
import com.kathareel.modelgateway.adapter.TextModelFactory;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.screenplay.adapter.EpisodeFeatureEpisodesToFilm;
import com.kathareel.screenplay.adapter.PostgresScreenplayRepository;
import com.kathareel.screenplay.adapter.ScreenplayApi;
import com.kathareel.screenplay.application.EditShot;
import com.kathareel.screenplay.application.ScreenplayRepository;
import com.kathareel.screenplay.application.ScreenplayWriter;
import com.kathareel.screenplay.application.WriteScreenplay;
import com.kathareel.story.adapter.PostgresStoryRepository;
import com.kathareel.story.adapter.StoryApi;
import com.kathareel.story.adapter.StoryPrinter;
import com.kathareel.story.application.CreateStories;
import com.kathareel.story.application.SelectStory;
import com.kathareel.story.application.StoryJudge;
import com.kathareel.story.application.StoryRepository;
import com.kathareel.story.application.StoryWriter;
import com.kathareel.story.domain.Idea;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import java.io.IOException;
import java.net.BindException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Starts the app and is the only place where the parts are wired together.
 * With no arguments it opens the web screen; with an idea as arguments it prints stories in the terminal.
 */
public final class Main {

    private static final String DEFAULT_PORT = "8080";
    private static final String DEFAULT_LANGUAGE = "English";

    private Main() {
    }

    public static void main(String[] args) throws InterruptedException {
        Trace.addToLogs();
        Trace.start();
        try {
            start(Settings.load(Path.of(".env")), String.join(" ", args));
        } catch (RuntimeException e) {
            System.err.println("Failed: " + e.getMessage() + " (trace " + Trace.current() + ")");
            System.exit(1);
        }
    }

    private static void start(Settings settings, String idea) throws InterruptedException {
        System.out.println("Model provider: " + settings.require("KATHAREEL_PROVIDER"));
        Database database = Database.connect(settings);
        new SchemaMigrator(database).migrate();

        JsonModel model = new JsonModel(TextModelFactory.create(settings));
        StoryRepository stories = new PostgresStoryRepository(database);
        CreateStories createStories = new CreateStories(new StoryWriter(model), new StoryJudge(model), stories);

        if (!idea.isBlank()) {
            new StoryPrinter(System.out).print(createStories.from(Idea.of(idea)));
            return;
        }
        SeriesFormat format = SeriesFormat.shortSeries(
                settings.find("KATHAREEL_LANGUAGE").orElse(DEFAULT_LANGUAGE));
        EpisodeRepository episodes = new PostgresEpisodeRepository(database);
        startWeb(settings, List.of(
                new StoryApi(createStories, new SelectStory(stories), stories),
                episodeApi(model, format, stories, episodes),
                screenplayApi(model, format, episodes, new PostgresScreenplayRepository(database))));
        Thread.currentThread().join();
    }

    private static EpisodeApi episodeApi(
            JsonModel model, SeriesFormat format, StoryRepository stories, EpisodeRepository episodes) {
        WriteEpisodes writeEpisodes = new WriteEpisodes(
                new StoryFeaturePickedStories(stories), new EpisodeWriter(model, format), episodes);
        return new EpisodeApi(writeEpisodes, new EditEpisode(episodes), episodes);
    }

    private static ScreenplayApi screenplayApi(
            JsonModel model, SeriesFormat format, EpisodeRepository episodes, ScreenplayRepository screenplays) {
        WriteScreenplay writeScreenplay = new WriteScreenplay(
                new EpisodeFeatureEpisodesToFilm(episodes),
                new ScreenplayWriter(model, format.secondsPerEpisode(), format.language()),
                screenplays);
        return new ScreenplayApi(writeScreenplay, new EditShot(screenplays), screenplays);
    }

    private static void startWeb(Settings settings, List<WebFeature> features) {
        int port = Integer.parseInt(settings.find("KATHAREEL_PORT").orElse(DEFAULT_PORT));
        try {
            WebServer server = new WebServer(port);
            server.page("/", "index.html", "text/html");
            server.page("/app.css", "app.css", "text/css");
            for (String script : List.of("app.js", "stories.js", "episodes.js", "screenplay.js", "screen.js")) {
                server.page("/" + script, script, "text/javascript");
            }
            server.get("/api/info", () -> Map.of("provider", settings.require("KATHAREEL_PROVIDER")));
            features.forEach(feature -> feature.addTo(server));
            server.start();
            System.out.println("Open http://localhost:" + server.port() + "  (press Ctrl+C to stop)");
        } catch (BindException e) {
            throw new IllegalStateException(
                    "Port " + port + " is in use. Set KATHAREEL_PORT to another number in .env.", e);
        } catch (IOException e) {
            throw new IllegalStateException("Could not start the web screen: " + e.getMessage(), e);
        }
    }
}
