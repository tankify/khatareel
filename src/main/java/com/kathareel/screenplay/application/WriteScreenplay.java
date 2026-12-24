package com.kathareel.screenplay.application;

import com.kathareel.screenplay.domain.EpisodeToFilm;
import com.kathareel.screenplay.domain.Screenplay;
import java.util.UUID;

/** Use case: one episode in, saved screenplay out. Running it again replaces that episode's screenplay only. */
public final class WriteScreenplay {

    private static final System.Logger LOG = System.getLogger(WriteScreenplay.class.getName());

    private final EpisodesToFilm episodes;
    private final ScreenplayWriter writer;
    private final ScreenplayRepository repository;

    public WriteScreenplay(EpisodesToFilm episodes, ScreenplayWriter writer, ScreenplayRepository repository) {
        this.episodes = episodes;
        this.writer = writer;
        this.repository = repository;
    }

    public Screenplay forEpisode(UUID episodeId) {
        EpisodeToFilm episode = episodes.find(episodeId)
                .orElseThrow(() -> new IllegalArgumentException("Episode " + episodeId + " was not found."));
        LOG.log(System.Logger.Level.INFO, "Writing the screenplay of episode {0}", episode.number());
        Screenplay screenplay = writer.write(episode);
        repository.save(screenplay);
        LOG.log(System.Logger.Level.INFO, "Saved a screenplay of {0} seconds", screenplay.totalSeconds());
        return screenplay;
    }
}
