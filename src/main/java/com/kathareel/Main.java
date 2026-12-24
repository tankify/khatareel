package com.kathareel;

import com.kathareel.config.Settings;
import com.kathareel.modelgateway.adapter.TextModelFactory;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.story.adapter.JsonFileStoryRepository;
import com.kathareel.story.adapter.StoryPrinter;
import com.kathareel.story.application.CreateStories;
import com.kathareel.story.application.StoryJudge;
import com.kathareel.story.application.StoryWriter;
import com.kathareel.story.domain.Idea;
import java.nio.file.Path;
import java.util.Scanner;
import java.util.UUID;

/** Starts the app and is the only place where the parts are wired together. */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        String traceId = UUID.randomUUID().toString().substring(0, 8);
        putTraceIdInEveryLogLine(traceId);
        try {
            Settings settings = Settings.load(Path.of(".env"));
            announceProvider(settings.require("KATHAREEL_PROVIDER"));
            CreateStories createStories = wire(settings);
            new StoryPrinter(System.out).print(createStories.from(readIdea(args)));
        } catch (RuntimeException e) {
            System.err.println("Failed: " + e.getMessage() + " (trace " + traceId + ")");
            System.exit(1);
        }
    }

    private static void announceProvider(String provider) {
        System.out.println("Model provider: " + provider);
        if (provider.equals("sample")) {
            System.out.println("SAMPLE MODE: the stories below are canned and ignore your idea.");
            System.out.println("For real stories, set KATHAREEL_PROVIDER to gemini or anthropic in .env.");
        }
    }

    private static CreateStories wire(Settings settings) {
        JsonModel model = new JsonModel(TextModelFactory.create(settings));
        return new CreateStories(
                new StoryWriter(model),
                new StoryJudge(model),
                new JsonFileStoryRepository(Path.of("data", "stories")));
    }

    private static Idea readIdea(String[] args) {
        if (args.length > 0) {
            return Idea.of(String.join(" ", args));
        }
        System.out.print("Your idea: ");
        Scanner input = new Scanner(System.in);
        return Idea.of(input.hasNextLine() ? input.nextLine() : "");
    }

    private static void putTraceIdInEveryLogLine(String traceId) {
        System.setProperty("java.util.logging.SimpleFormatter.format",
                "%1$tT %4$s [trace " + traceId + "] %5$s%6$s%n");
    }
}
