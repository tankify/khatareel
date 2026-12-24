package com.kathareel.video.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.kathareel.video.domain.Clip;
import com.kathareel.video.domain.Clip.Kind;
import com.kathareel.video.domain.CutPlan;
import com.kathareel.video.domain.EpisodeToCut;
import com.kathareel.video.domain.ShotToCut;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class VideoCutterTest {

    private final VideoCutter cutter = new VideoCutter();

    @Test
    void aShotWaitsUntilItsLineIsFinished() {
        CutPlan plan = cutter.plan(episode(false, List.of(
                new ShotToCut(1, "a.png", "", 0, "", 3),
                new ShotToCut(2, "b.png", "short.wav", 1_000, "Hi", 4),
                new ShotToCut(3, "c.png", "long.wav", 4_010, "A long line", 2))));

        List<Clip> clips = plan.clips();
        assertEquals(List.of(75, 90, 120, 142, 75), clips.stream().map(Clip::frames).toList());
        assertEquals((75 + 90 + 120 + 142 + 75) * 1000 / 30, plan.milliseconds());
        for (int i = 2; i < clips.size() - 1; i++) {
            assertFalse(clips.get(i).movement() == clips.get(i - 1).movement());
        }
    }

    @Test
    void startsWithTheTitleAndEndsTheSeries() {
        List<ShotToCut> shots = List.of(new ShotToCut(1, "a.png", "", 0, "", 3));

        CutPlan middle = cutter.plan(episode(false, shots));
        CutPlan last = cutter.plan(episode(true, shots));

        assertEquals("Episode 2\nThe Tip", middle.clips().get(0).text());
        assertEquals(Kind.TITLE, middle.clips().get(0).kind());
        assertEquals("To be continued", middle.clips().get(2).text());
        assertEquals("The End", last.clips().get(2).text());
        assertThrows(IllegalArgumentException.class, () -> cutter.plan(episode(true, List.of())));
    }

    private static EpisodeToCut episode(boolean last, List<ShotToCut> shots) {
        return new EpisodeToCut(UUID.randomUUID(), 2, "The Tip", last, shots, "");
    }
}
