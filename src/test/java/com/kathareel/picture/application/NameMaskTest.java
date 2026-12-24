package com.kathareel.picture.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class NameMaskTest {

    private final NameMask mask = new NameMask(Map.of(
            "Coach Kadam", "the coach with the moustache", "Kadam", "the coach with the moustache",
            "Kabir", "the boy with the red band"));

    @Test
    void replacesTheLongestNameAndKeepsPossessives() {
        assertEquals("the coach with the moustache nods. the boy with the red band's ball flies.",
                mask.hide("Coach Kadam nods. KABIR's ball flies."));
    }

    @Test
    void leavesWordsThatOnlyContainAName() {
        assertEquals("Kabira waits.", mask.hide("Kabira waits."));
        assertFalse(mask.findsNameIn("Kabira waits."));
        assertTrue(mask.findsNameIn("Is Kadam here?"));
    }

    @Test
    void doesNothingWithoutNames() {
        assertEquals("A bench.", new NameMask(Map.of()).hide("A bench."));
    }
}
