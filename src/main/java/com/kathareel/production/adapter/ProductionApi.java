package com.kathareel.production.adapter;

import com.kathareel.job.JobApi.JobView;
import com.kathareel.job.JobQueue;
import com.kathareel.production.application.MakeEpisode;
import com.kathareel.production.application.MakeSeries;
import com.kathareel.production.application.ProductionLine;
import com.kathareel.web.Role;
import com.kathareel.web.Visitor;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import java.util.UUID;

/** Starts the background jobs that make videos. */
public final class ProductionApi implements WebFeature {

    private final ProductionLine line;
    private final JobQueue queue;

    public ProductionApi(ProductionLine line, JobQueue queue) {
        this.line = line;
        this.queue = queue;
    }

    @Override
    public void addTo(WebServer server) {
        server.postAs("/api/productions/episode", Role.CREATOR, EpisodeRequest.class, this::makeEpisode);
        server.postAs("/api/productions/series", Role.CREATOR, SeriesRequest.class, this::makeSeries);
    }

    private JobView makeEpisode(Visitor visitor, EpisodeRequest request) {
        if (request.episodeId() == null) {
            throw new IllegalArgumentException("The request needs an episodeId.");
        }
        int number = line.numberOf(request.episodeId());
        line.shotsToDraw(request.episodeId()); // fails now, not later, when there is no screenplay
        return JobView.of(queue.add(MakeEpisode.KIND, request.episodeId(), "Video of episode " + number,
                visitor.name()));
    }

    private JobView makeSeries(Visitor visitor, SeriesRequest request) {
        if (request.batchId() == null) {
            throw new IllegalArgumentException("The request needs a batchId.");
        }
        line.pickedStory(request.batchId()); // fails now, not later, when no story is picked
        return JobView.of(queue.add(MakeSeries.KIND, request.batchId(), "Videos of all episodes", visitor.name()));
    }

    record EpisodeRequest(UUID episodeId) {
    }

    record SeriesRequest(UUID batchId) {
    }
}
