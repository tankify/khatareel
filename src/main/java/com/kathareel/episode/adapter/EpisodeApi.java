package com.kathareel.episode.adapter;

import com.kathareel.episode.application.EditEpisode;
import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.episode.application.WriteEpisodes;
import com.kathareel.episode.domain.Episode;
import com.kathareel.episode.domain.EpisodePlan;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import java.util.List;
import java.util.UUID;

/** Offers the episode use cases to the web screen. */
public final class EpisodeApi implements WebFeature {

    private final WriteEpisodes writeEpisodes;
    private final EditEpisode editEpisode;
    private final EpisodeRepository repository;

    public EpisodeApi(WriteEpisodes writeEpisodes, EditEpisode editEpisode, EpisodeRepository repository) {
        this.writeEpisodes = writeEpisodes;
        this.editEpisode = editEpisode;
        this.repository = repository;
    }

    @Override
    public void addTo(WebServer server) {
        server.getById("/api/episodes", "storyId", this::find);
        server.post("/api/episodes/write", WriteRequest.class, this::write);
        server.post("/api/episodes/edit", EditRequest.class, this::edit);
    }

    private PlanView find(UUID storyId) {
        return repository.findByStory(storyId).map(PlanView::of).orElse(new PlanView(storyId, List.of()));
    }

    private PlanView write(WriteRequest request) {
        requireId(request.batchId(), "batchId");
        return PlanView.of(writeEpisodes.forBatch(request.batchId()));
    }

    private PlanView edit(EditRequest request) {
        requireId(request.storyId(), "storyId");
        requireId(request.episodeId(), "episodeId");
        return PlanView.of(editEpisode.edit(request.storyId(), request.episodeId(),
                request.title(), request.summary(), request.cliffhanger()));
    }

    private static void requireId(UUID id, String name) {
        if (id == null) {
            throw new IllegalArgumentException("The request needs a " + name + ".");
        }
    }

    record WriteRequest(UUID batchId) {
    }

    record EditRequest(UUID storyId, UUID episodeId, String title, String summary, String cliffhanger) {
    }

    record PlanView(UUID storyId, List<EpisodeView> episodes) {

        static PlanView of(EpisodePlan plan) {
            return new PlanView(plan.storyId(), plan.episodes().stream().map(EpisodeView::of).toList());
        }
    }

    record EpisodeView(UUID id, int number, String title, String summary, String cliffhanger) {

        static EpisodeView of(Episode episode) {
            return new EpisodeView(episode.id(), episode.number(), episode.title(),
                    episode.summary(), episode.cliffhanger());
        }
    }
}
