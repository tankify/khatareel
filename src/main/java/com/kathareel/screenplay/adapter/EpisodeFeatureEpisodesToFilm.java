package com.kathareel.screenplay.adapter;

import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.screenplay.application.EpisodesToFilm;
import com.kathareel.screenplay.domain.EpisodeToFilm;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Gets episodes from the episode feature. This is the only link between the two features. */
public final class EpisodeFeatureEpisodesToFilm implements EpisodesToFilm {

    private final EpisodeRepository episodes;

    public EpisodeFeatureEpisodesToFilm(EpisodeRepository episodes) {
        this.episodes = episodes;
    }

    @Override
    public Optional<EpisodeToFilm> find(UUID episodeId) {
        return episodes.findByEpisode(episodeId).flatMap(plan -> {
            String outline = plan.episodes().stream()
                    .map(episode -> episode.number() + ". " + episode.title() + ": " + episode.summary())
                    .collect(Collectors.joining("\n"));
            return plan.episodes().stream()
                    .filter(episode -> episode.id().equals(episodeId))
                    .map(episode -> new EpisodeToFilm(episode.id(), episode.number(), episode.title(),
                            episode.summary(), episode.cliffhanger(), outline))
                    .findFirst();
        });
    }
}
