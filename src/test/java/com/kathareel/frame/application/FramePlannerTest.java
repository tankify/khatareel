package com.kathareel.frame.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.frame.domain.FramePlan;
import com.kathareel.frame.domain.ShotAsset;
import com.kathareel.frame.domain.ShotAsset.Kind;
import com.kathareel.frame.domain.ShotToDraw;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FramePlannerTest {

    private static final ShotAsset COACH = asset(Kind.CHARACTER, "Coach Kadam", "the coach with the moustache", true);
    private static final ShotAsset KABIR = asset(Kind.CHARACTER, "Kabir", "the boy with the red band", true);
    private static final ShotAsset PARK = asset(Kind.PLACE, "Shivaji Park", "the dusty park", true);
    private static final ShotAsset WATCH = asset(Kind.PROP, "stopwatch", "a silver stopwatch", true);
    private static final List<ShotAsset> ALL = List.of(COACH, KABIR, PARK, WATCH);

    private final FramePlanner planner = new FramePlanner("Test style.");

    @Test
    void usesOnlyTheAssetsOfThisShotInAFixedOrder() {
        FramePlan plan = planner.plan(shot("Coach Kadam taps a stopwatch.", "Coach Kadam"), ALL);

        assertEquals(List.of(COACH, PARK, WATCH), plan.references());
        assertTrue(plan.prompt().startsWith("Image 1 shows the coach with the moustache. Image 2 shows the dusty park. "
                + "Image 3 shows a silver stopwatch."));
    }

    @Test
    void neverSendsAPersonsName() {
        String prompt = planner.plan(shot("Coach Kadam looks at Kabir.", "Coach Kadam"), ALL).prompt();

        assertTrue(prompt.contains("the coach with the moustache looks at the boy with the red band."));
        assertFalse(prompt.contains("Kadam"));
        assertFalse(prompt.contains("Kabir"));
    }

    @Test
    void waitsForLocksButOnlyThoseItNeeds() {
        ShotAsset openWatch = asset(Kind.PROP, "stopwatch", "a silver stopwatch", false);
        List<ShotAsset> assets = List.of(COACH, KABIR, PARK, openWatch);

        assertEquals(2, planner.plan(shot("Coach Kadam nods.", "Coach Kadam"), assets).references().size());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> planner.plan(shot("He taps the stopwatch.", "Coach Kadam"), assets));
        assertTrue(e.getMessage().contains("stopwatch"));
    }

    @Test
    void saysWhoHasNoLook() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> planner.plan(shot("Meera waves.", "Meera"), ALL));

        assertTrue(e.getMessage().contains("Meera has no look yet"));
    }

    private static ShotToDraw shot(String action, String... characters) {
        return new ShotToDraw(UUID.randomUUID(), 1, action, "firm", List.of(characters), "Shivaji Park", "Afternoon");
    }

    private static ShotAsset asset(Kind kind, String name, String label, boolean locked) {
        return new ShotAsset(UUID.randomUUID(), kind, name, List.of(name), label, "look", "a.png", locked);
    }
}
