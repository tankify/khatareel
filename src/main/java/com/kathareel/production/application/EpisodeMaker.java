package com.kathareel.production.application;

import com.kathareel.job.JobHandler.Progress;
import com.kathareel.production.application.ProductionLine.Item;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Does the steps of one episode and tells people how far it is. The jobs are built from these. */
final class EpisodeMaker {

    private final ProductionLine line;

    EpisodeMaker(ProductionLine line) {
        this.line = line;
    }

    void run(Step step, UUID episodeId, Progress progress) {
        switch (step) {
            case SCREENPLAYS -> writeScreenplay(episodeId, progress);
            case SCREENPLAYS_AGAIN -> rewriteScreenplay(episodeId, progress);
            case PICTURES -> drawPictures(episodeId, progress);
            case VOICES -> recordVoices(episodeId, progress);
            case VIDEOS -> {
                drawPictures(episodeId, progress);
                recordVoices(episodeId, progress);
                makeVideo(episodeId, progress);
            }
            case LOOKS -> throw new IllegalArgumentException("Looks belong to the whole series, not to one episode.");
        }
    }

    /** Does the same work for each item, with a count that people can follow. */
    static void each(List<Item> items, String doing, Progress progress, Consumer<UUID> work) {
        for (int i = 0; i < items.size(); i++) {
            progress.step(doing + " " + items.get(i).name() + ", " + (i + 1) + " of " + items.size());
            work.accept(items.get(i).id());
        }
    }

    private void writeScreenplay(UUID episodeId, Progress progress) {
        if (!line.hasScreenplay(episodeId)) {
            rewriteScreenplay(episodeId, progress);
        }
    }

    private void rewriteScreenplay(UUID episodeId, Progress progress) {
        progress.step(nameOf(episodeId) + "writing the screenplay");
        line.writeScreenplay(episodeId);
    }

    private void drawPictures(UUID episodeId, Progress progress) {
        each(line.shotsToDraw(episodeId), nameOf(episodeId) + "drawing", progress,
                shotId -> line.drawShot(episodeId, shotId));
    }

    private void recordVoices(UUID episodeId, Progress progress) {
        each(line.linesToRecord(episodeId), nameOf(episodeId) + "recording", progress,
                shotId -> line.recordLine(episodeId, shotId));
    }

    private void makeVideo(UUID episodeId, Progress progress) {
        if (line.needsVideo(episodeId)) {
            String doing = nameOf(episodeId) + "making the video";
            progress.step(doing);
            line.makeVideo(episodeId, (ready, all) ->
                    progress.step(doing + ", " + ready + " of " + all + " clips ready"));
        }
    }

    private String nameOf(UUID episodeId) {
        return "Episode " + line.numberOf(episodeId) + ": ";
    }
}
