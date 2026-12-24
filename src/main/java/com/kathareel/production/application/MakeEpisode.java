package com.kathareel.production.application;

import com.kathareel.job.JobHandler;
import com.kathareel.production.application.ProductionLine.Item;
import java.util.List;
import java.util.UUID;

/** Background job: draws and records everything that an episode still needs, then makes its video. */
public final class MakeEpisode implements JobHandler {

    public static final String KIND = "EPISODE";

    private final ProductionLine line;

    public MakeEpisode(ProductionLine line) {
        this.line = line;
    }

    @Override
    public String kind() {
        return KIND;
    }

    @Override
    public void run(UUID episodeId, Progress progress) {
        String episode = "Episode " + line.numberOf(episodeId) + ": ";

        List<Item> shots = line.shotsToDraw(episodeId);
        for (int i = 0; i < shots.size(); i++) {
            progress.step(episode + "drawing " + shots.get(i).name() + ", " + (i + 1) + " of " + shots.size());
            line.drawShot(episodeId, shots.get(i).id());
        }

        List<Item> lines = line.linesToRecord(episodeId);
        for (int i = 0; i < lines.size(); i++) {
            progress.step(episode + "recording " + lines.get(i).name() + ", " + (i + 1) + " of " + lines.size());
            line.recordLine(episodeId, lines.get(i).id());
        }

        if (line.needsVideo(episodeId)) {
            progress.step(episode + "making the video");
            line.makeVideo(episodeId, (ready, all) ->
                    progress.step(episode + "making the video, " + ready + " of " + all + " clips ready"));
        }
    }
}
