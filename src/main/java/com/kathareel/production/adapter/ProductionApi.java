package com.kathareel.production.adapter;

import com.kathareel.job.JobApi.JobView;
import com.kathareel.job.JobQueue;
import com.kathareel.production.application.MakeSeries;
import com.kathareel.production.application.ProductionLine;
import com.kathareel.production.application.ProductionLine.EpisodeRef;
import com.kathareel.production.application.Step;
import com.kathareel.web.Role;
import com.kathareel.web.Visitor;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** Starts the background jobs, and shows how far each episode is. */
public final class ProductionApi implements WebFeature {

    private final ProductionLine line;
    private final JobQueue queue;

    public ProductionApi(ProductionLine line, JobQueue queue) {
        this.line = line;
        this.queue = queue;
    }

    @Override
    public void addTo(WebServer server) {
        server.postAs("/api/productions/episode", Role.CREATOR, EpisodeRequest.class, this::makeForEpisode);
        server.postAs("/api/productions/all", Role.CREATOR, AllRequest.class, this::makeForAll);
        server.postAs("/api/productions/series", Role.CREATOR, SeriesRequest.class, this::makeSeries);
        server.getById("/api/productions/progress", "storyId", line::progressOf);
    }

    private JobView makeForEpisode(Visitor visitor, EpisodeRequest request) {
        require(request.episodeId(), "episodeId");
        require(request.step(), "step");
        requireScreenplays(request.step(), List.of(
                new EpisodeRef(request.episodeId(), line.numberOf(request.episodeId()))));
        String title = request.step().title() + " of episode " + line.numberOf(request.episodeId());
        return JobView.of(queue.add(request.step().kindForEpisode(), request.episodeId(), title, visitor.name()));
    }

    private JobView makeForAll(Visitor visitor, AllRequest request) {
        require(request.batchId(), "batchId");
        require(request.step(), "step");
        requireScreenplays(request.step(), line.savedEpisodes(line.pickedStory(request.batchId())));
        String title = request.step() == Step.LOOKS
                ? request.step().title() : request.step().title() + " of all episodes";
        return JobView.of(queue.add(request.step().kindForAll(), request.batchId(), title, visitor.name()));
    }

    private JobView makeSeries(Visitor visitor, SeriesRequest request) {
        require(request.batchId(), "batchId");
        line.pickedStory(request.batchId()); // fails now, not later, when no story is picked
        return JobView.of(queue.add(MakeSeries.KIND, request.batchId(), "The whole series", visitor.name()));
    }

    /** Says at once what is missing, instead of letting the job fail later. */
    private void requireScreenplays(Step step, List<EpisodeRef> episodes) {
        if (episodes.isEmpty()) {
            throw new IllegalArgumentException("Write the episodes first.");
        }
        String missing = episodes.stream()
                .filter(episode -> step.needsScreenplay() && !line.hasScreenplay(episode.id()))
                .map(episode -> String.valueOf(episode.number()))
                .collect(Collectors.joining(", "));
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Write the screenplay first. Missing for episode " + missing + ".");
        }
    }

    private static void require(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("The request needs a " + name + ".");
        }
    }

    record EpisodeRequest(UUID episodeId, Step step) {
    }

    record AllRequest(UUID batchId, Step step) {
    }

    record SeriesRequest(UUID batchId) {
    }
}
