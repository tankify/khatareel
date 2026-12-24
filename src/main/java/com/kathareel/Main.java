package com.kathareel;

import com.kathareel.config.Logs;
import com.kathareel.config.Settings;
import com.kathareel.config.Trace;
import com.kathareel.database.Database;
import com.kathareel.database.SchemaMigrator;
import com.kathareel.picture.adapter.ImageModelFactory;
import com.kathareel.story.adapter.StoryPrinter;
import com.kathareel.story.domain.Idea;
import com.kathareel.voice.adapter.SpeechModelFactory;
import com.kathareel.web.WebServer;
import java.io.IOException;
import java.net.BindException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Starts the app.
 * With no arguments it opens the web screen; with an idea as arguments it prints stories in the terminal.
 */
public final class Main {

    private static final String DEFAULT_PORT = "8080";
    private static final Path DATA_FOLDER = Path.of("data");
    private static final List<String> SCRIPTS = List.of("app.js", "stories.js", "episodes.js", "screenplay.js",
            "assets.js", "frames.js", "voices.js", "video.js", "jobs.js", "activity.js", "admin.js", "sign-in.js",
            "screen.js");

    private Main() {
    }

    public static void main(String[] args) throws InterruptedException {
        System.setProperty("java.awt.headless", "true"); // drawing words and sample pictures needs no window
        Logs.addTraceIds();
        Trace.start();
        try {
            start(Settings.load(Path.of(".env")), String.join(" ", args));
        } catch (RuntimeException e) {
            System.err.println("Failed: " + e.getMessage() + " (trace " + Trace.current() + ")");
            System.exit(1);
        }
    }

    private static void start(Settings settings, String idea) throws InterruptedException {
        Logs.alsoWriteTo(DATA_FOLDER.resolve("logs"));
        System.out.println("Model provider: " + settings.require("KATHAREEL_PROVIDER")
                + ", pictures: " + ImageModelFactory.providerIn(settings)
                + ", voices: " + SpeechModelFactory.providerIn(settings));
        Database database = Database.connect(settings);
        new SchemaMigrator(database).migrate();
        Monitoring monitoring = Monitoring.create(settings, database, DATA_FOLDER);
        Features features = new Features(settings, database, DATA_FOLDER, monitoring);
        monitoring.start();

        if (!idea.isBlank()) {
            new StoryPrinter(System.out).print(features.createStories().from(Idea.of(idea)));
            return;
        }
        features.signEveryoneOut();
        WebServer server = startWeb(settings, features);
        features.jobs().start();
        stopInOrder(server, features, monitoring, database);
        Thread.currentThread().join();
    }

    private static WebServer startWeb(Settings settings, Features features) {
        int port = Integer.parseInt(settings.find("KATHAREEL_PORT").orElse(DEFAULT_PORT));
        try {
            WebServer server = new WebServer(port, features.gate());
            server.page("/", "index.html", "text/html");
            server.page("/sign-in", "sign-in.html", "text/html");
            server.page("/app.css", "app.css", "text/css");
            SCRIPTS.forEach(script -> server.page("/" + script, script, "text/javascript"));
            server.get("/api/info", () -> Map.of(
                    "provider", settings.require("KATHAREEL_PROVIDER"),
                    "imageProvider", ImageModelFactory.providerIn(settings),
                    "voiceProvider", SpeechModelFactory.providerIn(settings)));
            features.forTheWeb().forEach(feature -> feature.addTo(server));
            server.start();
            System.out.println("Open http://localhost:" + server.port() + "  (press Ctrl+C to stop)");
            return server;
        } catch (BindException e) {
            throw new IllegalStateException(
                    "Port " + port + " is in use. Set KATHAREEL_PORT to another number in .env.", e);
        } catch (IOException e) {
            throw new IllegalStateException("Could not start the web screen: " + e.getMessage(), e);
        }
    }

    /** On Ctrl+C: no new requests, unfinished jobs back in the queue, then the database. */
    private static void stopInOrder(WebServer server, Features features, Monitoring monitoring, Database database) {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop();
            features.jobs().stop();
            monitoring.stop();
            database.close();
        }, "shutdown"));
    }
}
