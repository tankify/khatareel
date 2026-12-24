package com.kathareel.production.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Two episodes; the second has no screenplay yet, and the first misses one picture and one voice. */
class StepsTest {

    private static final UUID BATCH = UUID.randomUUID();
    private static final UUID FIRST = UUID.randomUUID();
    private static final UUID SECOND = UUID.randomUUID();

    private final List<String> done = new ArrayList<>();
    private final List<String> steps = new ArrayList<>();
    private final ProductionLine line = new FakeLine();

    @Test
    void writesOnlyMissingScreenplaysUnlessAskedForNewOnes() {
        runForAll(Step.SCREENPLAYS);
        assertEquals(List.of("write 2"), done);
        assertEquals(List.of("Episode 2: writing the screenplay"), steps);

        done.clear();
        runForAll(Step.SCREENPLAYS_AGAIN);
        assertEquals(List.of("write 1", "write 2"), done);
    }

    @Test
    void doesOneStepForEveryEpisode() {
        runForAll(Step.PICTURES);
        runForAll(Step.VOICES);

        assertEquals(List.of("draw 1", "draw 2", "record 1", "record 2"), done);
        assertEquals("Episode 1: drawing shot 4, 1 of 1", steps.get(0));
    }

    @Test
    void aVideoFirstGetsItsPicturesAndVoices() {
        new MakeEpisodeStep(Step.VIDEOS, line).run(FIRST, steps::add);

        assertEquals(List.of("draw 1", "record 1", "video 1"), done);
    }

    @Test
    void looksBelongToTheWholeSeries() {
        runForAll(Step.LOOKS);

        assertEquals(List.of("look"), done);
        assertThrows(IllegalArgumentException.class,
                () -> new MakeEpisodeStep(Step.LOOKS, line).run(FIRST, steps::add));
    }

    private void runForAll(Step step) {
        new MakeStepForAll(step, line).run(BATCH, steps::add);
    }

    private final class FakeLine implements ProductionLine {

        private final List<Item> oneShot = List.of(new Item(UUID.randomUUID(), "shot 4"));

        @Override
        public UUID pickedStory(UUID batchId) {
            assertEquals(BATCH, batchId);
            return UUID.randomUUID();
        }

        @Override
        public List<EpisodeRef> episodes(UUID batchId) {
            return List.of(new EpisodeRef(FIRST, 1), new EpisodeRef(SECOND, 2));
        }

        @Override
        public List<EpisodeRef> savedEpisodes(UUID storyId) {
            return episodes(BATCH);
        }

        @Override
        public List<EpisodeProgress> progressOf(UUID storyId) {
            return List.of();
        }

        @Override
        public boolean hasScreenplay(UUID episodeId) {
            return episodeId.equals(FIRST);
        }

        @Override
        public void writeScreenplay(UUID episodeId) {
            done.add("write " + numberOf(episodeId));
        }

        @Override
        public List<Item> looksToDraw(UUID storyId) {
            return oneShot;
        }

        @Override
        public void drawLook(UUID assetId) {
            done.add("look");
        }

        @Override
        public List<Item> looksToFinish(UUID storyId) {
            return oneShot;
        }

        @Override
        public void finishLook(UUID assetId) {
            done.add("finish");
        }

        @Override
        public List<Item> shotsToDraw(UUID episodeId) {
            return oneShot;
        }

        @Override
        public void drawShot(UUID episodeId, UUID shotId) {
            done.add("draw " + numberOf(episodeId));
        }

        @Override
        public List<Item> linesToRecord(UUID episodeId) {
            return oneShot;
        }

        @Override
        public void recordLine(UUID episodeId, UUID shotId) {
            done.add("record " + numberOf(episodeId));
        }

        @Override
        public boolean needsVideo(UUID episodeId) {
            return true;
        }

        @Override
        public void makeVideo(UUID episodeId, ClipCounter counter) {
            done.add("video " + numberOf(episodeId));
        }

        @Override
        public int numberOf(UUID episodeId) {
            return episodeId.equals(FIRST) ? 1 : 2;
        }
    }
}
