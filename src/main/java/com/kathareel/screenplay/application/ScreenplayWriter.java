package com.kathareel.screenplay.application;

import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.PromptTemplate;
import com.kathareel.screenplay.domain.EpisodeToFilm;
import com.kathareel.screenplay.domain.Scene;
import com.kathareel.screenplay.domain.Screenplay;
import com.kathareel.screenplay.domain.Shot;
import com.kathareel.screenplay.domain.Storytelling;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Agent that turns one episode into scenes and shots. */
public final class ScreenplayWriter {

    private static final PromptTemplate PROMPT = PromptTemplate.load("screenplay-writer-v2");
    /** A natural short episode is better than stretched shots, so there is more room below than above. */
    private static final int MAX_SECONDS_SHORT = 20;
    private static final int MAX_SECONDS_LONG = 15;
    /** How much of the time somebody speaks. Less than the lower share sounds like single sentences. */
    private static final double MIN_WORDS_PER_SECOND = 1.6;
    private static final double TARGET_WORDS_PER_SECOND = 2.0;
    private static final double MAX_WORDS_PER_SECOND = 2.4;

    private final JsonModel model;
    private final int targetSeconds;
    private final String language;
    private final Storytelling storytelling;

    public ScreenplayWriter(JsonModel model, int targetSeconds, String language) {
        this.model = model;
        this.targetSeconds = targetSeconds;
        this.language = language;
        this.storytelling = new Storytelling(words(MIN_WORDS_PER_SECOND), language.equalsIgnoreCase("English"));
    }

    public Screenplay write(EpisodeToFilm episode) {
        Prompt prompt = PROMPT.fill(Map.of(
                "seconds", String.valueOf(targetSeconds),
                "minWords", String.valueOf(words(TARGET_WORDS_PER_SECOND)),
                "maxWords", String.valueOf(words(MAX_WORDS_PER_SECOND)),
                "language", language,
                "outline", episode.seriesOutline(),
                "number", String.valueOf(episode.number()),
                "title", episode.title(),
                "summary", episode.summary(),
                "ending", episode.ending().isEmpty() ? "The series ends here." : episode.ending()));
        return model.askWithRules(prompt, Reply.class, reply -> toScreenplay(episode.id(), reply));
    }

    private Screenplay toScreenplay(UUID episodeId, Reply reply) {
        List<Scene> scenes = new ArrayList<>();
        int shotNumber = 1;
        for (SceneDraft scene : orEmpty(reply.scenes())) {
            List<Shot> shots = new ArrayList<>();
            for (ShotDraft shot : orEmpty(scene.shots())) {
                shots.add(toShot(shotNumber++, scene.place(), shot));
            }
            scenes.add(new Scene(UUID.randomUUID(), scenes.size() + 1, scene.place(), scene.timeOfDay(), shots));
        }
        Screenplay draft = new Screenplay(episodeId, scenes);
        storytelling.check(draft.shots().toList());
        return draft.fitTo(targetSeconds - MAX_SECONDS_SHORT, targetSeconds + MAX_SECONDS_LONG);
    }

    private int words(double perSecond) {
        return (int) Math.round(targetSeconds * perSecond);
    }

    /** Gives the line the time it needs, whatever length the model guessed. */
    private static Shot toShot(int number, String place, ShotDraft written) {
        ShotDraft draft = written.completed(place);
        int needed = Math.max(draft.seconds(), Shot.secondsToSay(draft.line()));
        int seconds = Math.clamp(needed, Shot.MIN_SECONDS, Shot.MAX_SECONDS);
        return new Shot(UUID.randomUUID(), number, draft.action(), draft.characters(),
                draft.speaker(), draft.line(), draft.emotion(), seconds);
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }

    /** What the model sends back. */
    record Reply(List<SceneDraft> scenes) {
    }

    record SceneDraft(String place, String timeOfDay, List<ShotDraft> shots) {
    }

    record ShotDraft(String action, List<String> characters, String speaker, String line,
                     String emotion, int seconds) {

        /** Fills small gaps that have one sensible answer, so they do not cost another call to the model. */
        ShotDraft completed(String place) {
            boolean silent = isBlank(line);
            String who = silent ? "" : isBlank(speaker) ? Shot.NARRATOR : speaker;
            boolean empty = characters == null || characters.isEmpty();
            String seen = !isBlank(action) ? action
                    : (empty ? "A wide view" : String.join(" and ", characters)) + " at this place: " + place;
            return new ShotDraft(seen, characters, who, silent ? "" : line, emotion, seconds);
        }

        private static boolean isBlank(String text) {
            return text == null || text.isBlank();
        }
    }
}
