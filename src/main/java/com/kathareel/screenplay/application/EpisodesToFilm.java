package com.kathareel.screenplay.application;

import com.kathareel.screenplay.domain.EpisodeToFilm;
import java.util.Optional;
import java.util.UUID;

/** What this feature needs from the episode feature. */
public interface EpisodesToFilm {

    Optional<EpisodeToFilm> find(UUID episodeId);
}
