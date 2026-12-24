package com.kathareel.screenplay.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StorytellingTest {

    private static final String OPENING = "Yuvraj waited in the park because he wanted to bat.";

    private final Storytelling rules = new Storytelling(10, true);

    @Test
    void aPersonIsIntroducedByOnePartOfTheName() {
        rules.check(List.of(shot(1, "Narrator", OPENING), shot(2, "Narrator", "Then Sachin's shadow fell on him."),
                shot(3, "Sachin Tendulkar", "What went wrong?")));
    }

    @Test
    void aTitleIsNoIntroduction() {
        List<Shot> shots = List.of(shot(1, "Narrator", OPENING), shot(2, "Narrator", "The coach was angry."),
                shot(3, "Coach Kadam", "Twenty minutes left."));

        String problem = assertThrows(IllegalArgumentException.class, () -> rules.check(shots)).getMessage();

        assertTrue(problem.startsWith("Coach Kadam speaks in shot 3 before"));
        new Storytelling(10, false).check(shots);
    }

    @Test
    void theNarratorMustComeFirst() {
        List<Shot> shots = List.of(shot(1, "Narrator", OPENING), shot(2, "Meera", "Hello there, everyone."),
                shot(3, "Narrator", "That was Meera."));

        String problem = assertThrows(IllegalArgumentException.class, () -> rules.check(shots)).getMessage();

        assertEquals(1, problem.split("Meera speaks").length - 1);
    }

    private static Shot shot(int number, String speaker, String line) {
        List<String> characters = speaker.equals("Narrator") ? List.of() : List.of(speaker);
        return new Shot(UUID.randomUUID(), number, "Something happens", characters, speaker, line, "Calm", 8);
    }
}
