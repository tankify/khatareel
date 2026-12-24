package com.kathareel.screenplay.application;

import com.kathareel.screenplay.domain.Screenplay;
import java.util.Optional;
import java.util.UUID;

/** Where screenplays are kept. */
public interface ScreenplayRepository {

    /** Saves the screenplay as the episode's only one. */
    void save(Screenplay screenplay);

    Optional<Screenplay> findByEpisode(UUID episodeId);
}
