package com.kathareel.production.application;

import com.kathareel.job.JobHandler;
import com.kathareel.production.application.ProductionLine.EpisodeRef;
import com.kathareel.production.application.ProductionLine.Item;
import java.util.List;
import java.util.UUID;

/**
 * Background job: takes a picked story all the way to one video per episode, without questions.
 * Its subject is the batch of stories for one idea.
 */
public final class MakeSeries implements JobHandler {

    public static final String KIND = "SERIES";

    private final ProductionLine line;
    private final MakeEpisode makeEpisode;

    public MakeSeries(ProductionLine line, MakeEpisode makeEpisode) {
        this.line = line;
        this.makeEpisode = makeEpisode;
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
            progress.step("Writing the screenplay of episode " + episode.number());
            line.writeScreenplay(episode.id());
        }

        progress.step("Describing characters, places and props");
        List<Item> looks = line.looksToFinish(line.pickedStory(batchId));
        for (int i = 0; i < looks.size(); i++) {
            progress.step("Drawing " + looks.get(i).name() + ", " + (i + 1) + " of " + looks.size());
            line.finishLook(looks.get(i).id());
        }

        for (EpisodeRef episode : episodes) {
            makeEpisode.run(episode.id(), progress);
        }
    }
}
