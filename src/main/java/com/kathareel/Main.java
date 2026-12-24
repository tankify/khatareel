package com.kathareel;

import com.kathareel.config.Settings;
import com.kathareel.config.Trace;
import com.kathareel.database.Database;
import com.kathareel.database.SchemaMigrator;
import com.kathareel.modelgateway.adapter.TextModelFactory;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.story.adapter.PostgresStoryRepository;
import com.kathareel.story.adapter.StoryApi;
import com.kathareel.story.adapter.StoryPrinter;
import com.kathareel.story.application.CreateStories;
import com.kathareel.story.application.SelectStory;
import com.kathareel.story.application.StoryJudge;
import com.kathareel.story.application.StoryRepository;
import com.kathareel.story.application.StoryWriter;
import com.kathareel.story.domain.Idea;
import com.kathareel.web.WebServer;
import java.io.IOException;
import java.net.BindException;
import java.nio.file.Path;
import java.util.Map;

/**
 * Starts the app and is the only place where the parts are wired together.
 * With no arguments it opens the web screen; with an idea as arguments it prints stories in the terminal.
 */
public final class Main {

    private static final String DEFAULT_PORT = "8080";

    private Main() {
    }

    public static void main(String[] args) throws InterruptedException {
        Trace.addToLogs();
        Trace.start();
        try {
            Settings settings = Settings.load(Path.of(".env"));
            Database database = Database.connect(settings);
            new SchemaMigrator(database).migrate();
            StoryRepository repository = new PostgresStoryRepository(database);
            CreateStories createStories = createStories(settings, repository);

            System.out.println("Model provider: " + settings.require("KATHAREEL_PROVIDER"));
            if (args.length > 0) {
                new StoryPrinter(System.out).print(createStories.from(Idea.of(String.join(" ", args))));
                return;
            }
            startWeb(settings, new StoryApi(createStories, new SelectStory(repository), repository));
        } catch (RuntimeException e) {
            System.err.println("Failed: " + e.getMessage() + " (trace " + Trace.current() + ")");
            System.exit(1);
        }
        Thread.currentThread().join();
    }

    private static CreateStories createStories(Settings settings, StoryRepository repository) {
        JsonModel model = new JsonModel(TextModelFactory.create(settings));
        return new CreateStories(new StoryWriter(model), new StoryJudge(model), repository);
    }

    private static void startWeb(Settings settings, StoryApi storyApi) {
        int port = Integer.parseInt(settings.find("KATHAREEL_PORT").orElse(DEFAULT_PORT));
        try {
            WebServer server = new WebServer(port);
            server.page("/", "index.html", "text/html");
            server.page("/app.css", "app.css", "text/css");
            server.page("/app.js", "app.js", "text/javascript");
            server.get("/api/info", () -> Map.of("provider", settings.require("KATHAREEL_PROVIDER")));
            storyApi.addTo(server);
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
