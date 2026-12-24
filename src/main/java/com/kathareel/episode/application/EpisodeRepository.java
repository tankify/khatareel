package com.kathareel.episode.application;

import com.kathareel.episode.domain.EpisodePlan;
import java.util.Optional;
import java.util.UUID;

/** Where episode outlines are kept. */
public interface EpisodeRepository {

    /** Saves the plan as the story's only outline. Episodes that are no longer in it are removed. */
    void save(EpisodePlan plan);

    Optional<EpisodePlan> findByStory(UUID storyId);

    /** The whole outline that this episode belongs to. */
    Optional<EpisodePlan> findByEpisode(UUID episodeId);
}
