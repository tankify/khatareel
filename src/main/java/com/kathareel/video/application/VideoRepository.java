package com.kathareel.video.application;

import com.kathareel.video.domain.EpisodeVideo;
import java.util.Optional;
import java.util.UUID;

/** Where finished videos are recorded. The files are kept elsewhere. */
public interface VideoRepository {

    /** Saves the video as the episode's only one. */
    void save(EpisodeVideo video);

    Optional<EpisodeVideo> findByEpisode(UUID episodeId);
}
