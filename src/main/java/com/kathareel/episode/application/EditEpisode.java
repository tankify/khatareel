package com.kathareel.episode.application;

import com.kathareel.episode.domain.EpisodePlan;
import java.util.UUID;

/** Use case: the creator changes the text of one episode. */
public final class EditEpisode {

    private final EpisodeRepository repository;

    public EditEpisode(EpisodeRepository repository) {
        this.repository = repository;
    }

    public EpisodePlan edit(UUID storyId, UUID episodeId, String title, String summary, String cliffhanger) {
        EpisodePlan plan = repository.findByStory(storyId)
                .orElseThrow(() -> new IllegalArgumentException("Story " + storyId + " has no episodes yet."));
        EpisodePlan updated = plan.rewriteEpisode(episodeId, title, summary, cliffhanger);
        repository.save(updated);
        return updated;
    }
}
