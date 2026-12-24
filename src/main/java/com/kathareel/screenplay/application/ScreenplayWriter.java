package com.kathareel.screenplay.application;

import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.PromptTemplate;
import com.kathareel.screenplay.domain.EpisodeToFilm;
import com.kathareel.screenplay.domain.Scene;
import com.kathareel.screenplay.domain.Screenplay;
import com.kathareel.screenplay.domain.Shot;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Agent that turns one episode into scenes and shots. */
public final class ScreenplayWriter {

    private static final PromptTemplate PROMPT = PromptTemplate.load("screenplay-writer-v1");
    /** A natural short episode is better than stretched shots, so there is more room below than above. */
    private static final int MAX_SECONDS_SHORT = 20;
    private static final int MAX_SECONDS_LONG = 10;

    private final JsonModel model;
    private final int targetSeconds;
    private final String language;

    public ScreenplayWriter(JsonModel model, int targetSeconds, String language) {
        this.model = model;
        this.targetSeconds = targetSeconds;
        this.language = language;
    }

    public Screenplay write(EpisodeToFilm episode) {
        Prompt prompt = PROMPT.fill(Map.of(
                "seconds", String.valueOf(targetSeconds),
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
        for (SceneDraft draft : orEmpty(reply.scenes())) {
            List<Shot> shots = new ArrayList<>();
            for (ShotDraft shot : orEmpty(draft.shots())) {
                shots.add(toShot(shotNumber++, shot));
            }
            scenes.add(new Scene(UUID.randomUUID(), scenes.size() + 1, draft.place(), draft.timeOfDay(), shots));
        }
        return new Screenplay(episodeId, scenes)
                .fitTo(targetSeconds - MAX_SECONDS_SHORT, targetSeconds + MAX_SECONDS_LONG);
    }

    /** Gives the line the time it needs, whatever length the model guessed. */
    private static Shot toShot(int number, ShotDraft draft) {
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
    }
}
