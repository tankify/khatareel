package com.kathareel.screenplay.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.screenplay.domain.EpisodeToFilm;
import com.kathareel.screenplay.domain.Screenplay;
import com.kathareel.screenplay.domain.Shot;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ScreenplayWriterTest {

    private static final EpisodeToFilm EPISODE = new EpisodeToFilm(
            UUID.randomUUID(), 2, "One Tip", "He tries and fails.", "Who is watching?", "1. The Bench\n2. One Tip");
    private static final String SILENT = shot("", "", 5);

    private static final String GOOD = scenes(SILENT, SILENT + "," + SILENT);

    private final List<Prompt> sent = new ArrayList<>();

    @Test
    void numbersShotsThroughTheWholeEpisode() {
        Screenplay screenplay = writerReplying(GOOD).write(EPISODE);

        assertEquals(EPISODE.id(), screenplay.episodeId());
        assertEquals(1, screenplay.scenes().get(0).shots().get(0).number());
        assertEquals(3, screenplay.scenes().get(1).shots().get(1).number());
    }

    @Test
    void givesALineTheTimeItNeeds() {
        String rushed = shot("Yuvraj", "one two three four five six seven eight nine ten", 1);

        Shot spoken = writerReplying(scenes(rushed, SILENT + "," + SILENT)).write(EPISODE).scenes().get(0).shots().get(0);

        assertTrue(spoken.seconds() >= 4);
    }

    @Test
    void sendsTheWholeOutlineAndThisEpisode() {
        writerReplying(GOOD).write(EPISODE);

        assertTrue(sent.get(0).input().contains("1. The Bench"));
        assertTrue(sent.get(0).input().contains("Episode 2: One Tip"));
        assertTrue(sent.get(0).input().contains("Who is watching?"));
    }

    @Test
    void asksAgainWhenAStrangerSpeaks() {
        String stranger = scenes(shot("Meera", "Hello", 3), SILENT);

        writerReplying(stranger, GOOD).write(EPISODE);

        assertTrue(sent.get(1).instructions().contains("Meera speaks in shot 1 but is not one of its characters"));
    }

    @Test
    void keepsNaturalLengthsWhenThereAreFewShots() {
        Screenplay screenplay = writerReplying(scenes(SILENT, SILENT)).write(EPISODE);

        assertEquals(10, screenplay.totalSeconds());
        assertEquals(1, sent.size());
    }

    private ScreenplayWriter writerReplying(String... replies) {
        JsonModel model = new JsonModel(prompt -> {
            sent.add(prompt);
            return replies[sent.size() - 1];
        });
        return new ScreenplayWriter(model, 20, "English");
    }

    private static String scenes(String firstShots, String secondShots) {
        return "{\"scenes\": [{\"place\": \"Bench\", \"timeOfDay\": \"Day\", \"shots\": [" + firstShots + "]},"
                + "{\"place\": \"Nets\", \"timeOfDay\": \"Day\", \"shots\": [" + secondShots + "]}]}";
    }

    private static String shot(String speaker, String line, int seconds) {
        return "{\"action\": \"He waits\", \"characters\": [\"Yuvraj\"], \"speaker\": \"" + speaker
                + "\", \"line\": \"" + line + "\", \"emotion\": \"Calm\", \"seconds\": " + seconds + "}";
    }
}
