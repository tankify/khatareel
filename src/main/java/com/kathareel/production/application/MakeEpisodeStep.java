package com.kathareel.production.application;

import com.kathareel.job.JobHandler;
import java.util.UUID;

/** Background job: one step of one episode. */
public final class MakeEpisodeStep implements JobHandler {

    private final Step step;
    private final EpisodeMaker maker;

    public MakeEpisodeStep(Step step, ProductionLine line) {
        this.step = step;
        this.maker = new EpisodeMaker(line);
    }

    @Override
    public String kind() {
        return step.kindForEpisode();
    }

    @Override
    public void run(UUID episodeId, Progress progress) {
        maker.run(step, episodeId, progress);
    }
}
