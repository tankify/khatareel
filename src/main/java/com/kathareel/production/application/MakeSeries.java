package com.kathareel.production.application;

import com.kathareel.job.JobHandler;
import com.kathareel.production.application.ProductionLine.EpisodeRef;
import java.util.List;
import java.util.UUID;

/**
 * Background job: takes a picked story all the way to one video per episode, without questions.
 * Its subject is the batch of stories for one idea.
 */
public final class MakeSeries implements JobHandler {

    public static final String KIND = "SERIES";

    private final ProductionLine line;
    private final EpisodeMaker maker;

    public MakeSeries(ProductionLine line) {
        this.line = line;
        this.maker = new EpisodeMaker(line);
    }

    @Override
    public String kind() {
        return KIND;
    }

    @Override
    public void run(UUID batchId, Progress progress) {
        progress.step("Writing the episodes");
        List<EpisodeRef> episodes = line.episodes(batchId);
        for (EpisodeRef episode : episodes) {
            maker.run(Step.SCREENPLAYS, episode.id(), progress);
        }

        progress.step("Describing characters, places and props");
        EpisodeMaker.each(line.looksToFinish(line.pickedStory(batchId)), "Drawing", progress, line::finishLook);

        for (EpisodeRef episode : episodes) {
            maker.run(Step.VIDEOS, episode.id(), progress);
        }
    }
}
