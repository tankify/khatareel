package com.kathareel.screenplay.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ScreenplayTest {

    private static final List<String> YUVRAJ = List.of("Yuvraj");
    private static final String TEN_WORDS = "one two three four five six seven eight nine ten";

    @Test
    void refusesALineThatDoesNotFitItsShot() {
        assertEquals(4, Shot.secondsToSay(TEN_WORDS));
        assertEquals(4, shot("Yuvraj", TEN_WORDS, 4).seconds());
        assertThrows(IllegalArgumentException.class, () -> shot("Yuvraj", TEN_WORDS, 3));
    }

    @Test
    void refusesASpeakerWhoIsNotInTheShot() {
        assertThrows(IllegalArgumentException.class, () -> shot("Coach Kadam", "Next!", 3));
        assertEquals("Narrator", shot("narrator", "Evening came.", 3).speaker());
        assertEquals("Yuvraj", shot("YUVRAJ", "Sir!", 3).speaker());
    }

    @Test
    void refusesALineWithoutASpeakerAndTheReverse() {
        assertThrows(IllegalArgumentException.class, () -> shot("", "Who said this?", 3));
        assertThrows(IllegalArgumentException.class, () -> shot("Yuvraj", "", 3));
    }

    @Test
    void shortensOnlyShotsThatCanBeShorter() {
        Screenplay fitted = screenplay(shot("Yuvraj", TEN_WORDS, 4), shot("", "", 8)).fitTo(8, 9);

        assertEquals(9, fitted.totalSeconds());
        assertEquals(4, fitted.scenes().get(0).shots().get(0).seconds());
        assertEquals(5, fitted.scenes().get(0).shots().get(1).seconds());
    }

    @Test
    void lengthensTheShortestShotsFirst() {
        Screenplay fitted = screenplay(shot("", "", 2), shot("", "", 6)).fitTo(10, 12);

        assertEquals(10, fitted.totalSeconds());
        assertEquals(4, fitted.scenes().get(0).shots().get(0).seconds());
    }

    @Test
    void saysWhyAnEpisodeCannotFit() {
        IllegalArgumentException tooShort = assertThrows(IllegalArgumentException.class,
                () -> screenplay(shot("", "", 8)).fitTo(50, 70));
        IllegalArgumentException tooLong = assertThrows(IllegalArgumentException.class,
                () -> screenplay(shot("Yuvraj", TEN_WORDS, 4)).fitTo(1, 3));

        assertTrue(tooShort.getMessage().contains("too short"));
        assertTrue(tooLong.getMessage().contains("too long"));
    }

    private static Shot shot(String speaker, String line, int seconds) {
        return new Shot(UUID.randomUUID(), 1, "He waits", YUVRAJ, speaker, line, "Calm", seconds);
    }

    private static Screenplay screenplay(Shot... shots) {
        return new Screenplay(UUID.randomUUID(),
                List.of(new Scene(UUID.randomUUID(), 1, "Park", "Evening", List.of(shots))));
    }
}
