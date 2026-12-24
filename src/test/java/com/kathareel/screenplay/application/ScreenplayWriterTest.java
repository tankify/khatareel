package com.kathareel.screenplay.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.screenplay.domain.EpisodeToFilm;
import com.kathareel.screenplay.domain.Screenplay;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ScreenplayWriterTest {

    private static final EpisodeToFilm EPISODE = new EpisodeToFilm(
            UUID.randomUUID(), 2, "One Tip", "He tries and fails.", "Who is watching?", "1. The Bench\n2. One Tip");
    private static final String OPENING = shot("Narrator",
            "In a dusty park in Mumbai, Yuvraj practised every day, because he wanted to make the team.", 7);
    private static final String LINE = shot("Yuvraj", "I missed again. What am I doing wrong?", 5);
    private static final String ENDING = shot("Narrator",
            "He did not know it yet, but the answer was standing right behind him.", 6);
    private static final String SILENT = shot("", "", 5);

    private static final String GOOD = scenes(OPENING, LINE + "," + ENDING);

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

        Screenplay screenplay = writerReplying(scenes(OPENING, rushed + "," + ENDING)).write(EPISODE);

        assertTrue(screenplay.scenes().get(1).shots().get(0).seconds() >= 4);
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
        String stranger = scenes(shot("Meera", "Hello", 3), ENDING);

        writerReplying(stranger, GOOD).write(EPISODE);

        assertTrue(sent.get(1).instructions().contains("Meera speaks in shot 1 but is not one of its characters"));
    }

    @Test
    void keepsNaturalLengthsWhenThereAreFewShots() {
        Screenplay screenplay = writerReplying(GOOD).write(EPISODE);

        assertEquals(18, screenplay.totalSeconds());
        assertEquals(1, sent.size());
    }

    @Test
    void showsTheModelItsOwnReplySoThatItCanMendIt() {
        String stranger = scenes(shot("Meera", "Hello", 3), ENDING);

        writerReplying(stranger, GOOD).write(EPISODE);

        assertTrue(sent.get(1).input().contains(stranger));
        assertTrue(sent.get(1).input().startsWith(sent.get(0).input()));
    }

    /** Small models sometimes leave a field empty. */
    @Test
    void fillsSmallGapsWithoutAskingAgain() {
        String noSpeaker = OPENING.replace("\"speaker\": \"Narrator\"", "\"speaker\": \"\"");
        String noAction = ENDING.replace("He waits", "");
        String noLine = LINE.replace("I missed again. What am I doing wrong?", "");

        var shots = writerReplying(scenes(noSpeaker, noLine + "," + LINE + "," + noAction)).write(EPISODE)
                .shots().toList();

        assertEquals(1, sent.size());
        assertEquals("Narrator", shots.get(0).speaker());
        assertEquals("", shots.get(1).speaker());
        assertEquals("Yuvraj at this place: Nets", shots.get(3).action());
    }

    /** This is what the first real videos were like: strangers saying single sentences. */
    @Test
    void sendsBackAnEpisodeThatNobodyCanFollow() {
        String fragments = scenes(shot("Yuvraj", "I failed again.", 3), SILENT + "," + SILENT + "," + SILENT);

        writerReplying(fragments, GOOD).write(EPISODE);

        String correction = sent.get(1).instructions();
        assertTrue(correction.contains("Shot 1 must be a Narrator line"));
        assertTrue(correction.contains("only 3 spoken words"));
        assertTrue(correction.contains("3 shots have no line"));
        assertTrue(correction.contains("The last shot needs a line"));
        assertTrue(correction.contains("Yuvraj speaks in shot 1 before the Narrator has introduced them"));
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
