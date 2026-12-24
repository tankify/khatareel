package com.kathareel.production.application;

import com.kathareel.job.JobHandler;
import com.kathareel.production.application.ProductionLine.EpisodeRef;
import java.util.UUID;

/**
 * Background job: one step for every episode of a series. Its subject is the batch of stories for one idea.
 * After an interruption it does only what is missing, except for new screenplays, which start again at the first.
 */
public final class MakeStepForAll implements JobHandler {

    private final Step step;
    private final ProductionLine line;
    private final EpisodeMaker maker;

    public MakeStepForAll(Step step, ProductionLine line) {
        this.step = step;
        this.line = line;
        this.maker = new EpisodeMaker(line);
    }

    @Override
    public String kind() {
        return step.kindForAll();
    }

    @Override
    public void run(UUID batchId, Progress progress) {
        UUID storyId = line.pickedStory(batchId);
        if (step == Step.LOOKS) {
            EpisodeMaker.each(line.looksToDraw(storyId), "Drawing", progress, line::drawLook);
            return;
        }
        for (EpisodeRef episode : line.savedEpisodes(storyId)) {
            maker.run(step, episode.id(), progress);
        }
    }
}
