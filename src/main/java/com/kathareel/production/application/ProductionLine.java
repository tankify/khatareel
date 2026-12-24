package com.kathareel.production.application;

import java.util.List;
import java.util.UUID;

/** Every step from a picked story to its videos, and what is still missing in each. */
public interface ProductionLine {

    /** @return the story that was picked for this idea */
    UUID pickedStory(UUID batchId);

    /** The episodes in order. They are written first if there are none. */
    List<EpisodeRef> episodes(UUID batchId);

    /** The episodes in order, or none if they are not written yet. */
    List<EpisodeRef> savedEpisodes(UUID storyId);

    /** How far each episode is, in order. */
    List<EpisodeProgress> progressOf(UUID storyId);

    boolean hasScreenplay(UUID episodeId);

    /** Replaces the screenplay if there is one. */
    void writeScreenplay(UUID episodeId);

    /** Characters, places and props without a picture. */
    List<Item> looksToDraw(UUID storyId);

    void drawLook(UUID assetId);

    /** Characters, places and props whose look is not locked yet. They are described first if there are none. */
    List<Item> looksToFinish(UUID storyId);

    /** Draws the look if it has no picture, and locks it. */
    void finishLook(UUID assetId);

    List<Item> shotsToDraw(UUID episodeId);

    void drawShot(UUID episodeId, UUID shotId);

    List<Item> linesToRecord(UUID episodeId);

    void recordLine(UUID episodeId, UUID shotId);

    boolean needsVideo(UUID episodeId);

    void makeVideo(UUID episodeId, ClipCounter counter);

    /** @return the number of an episode, for people to read */
    int numberOf(UUID episodeId);

    record EpisodeRef(UUID id, int number) {
    }

    /** What is finished in one episode, and what is not. Everything is zero while there is no screenplay. */
    record EpisodeProgress(UUID episodeId, int shots, int shotsToDraw, int lines, int linesToRecord,
                           boolean videoReady) {
    }

    /** One thing to do, with a name for people to read. */
    record Item(UUID id, String name) {
    }

    /** Told how many clips of a video are ready. */
    @FunctionalInterface
    interface ClipCounter {
        void clipReady(int ready, int all);
    }
}
