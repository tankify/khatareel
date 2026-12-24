package com.kathareel.episode.application;

import com.kathareel.episode.domain.EpisodePlan;
import com.kathareel.episode.domain.PickedStory;
import java.util.UUID;

/** Use case: picked story in, saved outline out. Running it again replaces the outline. */
public final class WriteEpisodes {

    private static final System.Logger LOG = System.getLogger(WriteEpisodes.class.getName());

    private final PickedStories stories;
    private final EpisodeWriter writer;
    private final EpisodeRepository repository;

    public WriteEpisodes(PickedStories stories, EpisodeWriter writer, EpisodeRepository repository) {
        this.stories = stories;
        this.writer = writer;
        this.repository = repository;
    }

    public EpisodePlan forBatch(UUID batchId) {
        PickedStory story = stories.findInBatch(batchId)
                .orElseThrow(() -> new IllegalArgumentException("Pick a story before writing episodes."));
        LOG.log(System.Logger.Level.INFO, "Writing episodes for story {0}", story.id());
        EpisodePlan plan = writer.write(story);
        repository.save(plan);
        LOG.log(System.Logger.Level.INFO, "Saved {0} episodes", plan.episodes().size());
        return plan;
    }
}
