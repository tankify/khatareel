package com.kathareel.episode.domain;

import java.util.List;
import java.util.UUID;

/** The outline of a series: all episodes of one story, in order. */
public record EpisodePlan(UUID storyId, List<Episode> episodes) {

    public EpisodePlan {
        episodes = List.copyOf(episodes);
        if (episodes.isEmpty()) {
            throw new IllegalArgumentException("A series needs at least one episode.");
        }
        for (int i = 0; i < episodes.size(); i++) {
            Episode episode = episodes.get(i);
            boolean last = i == episodes.size() - 1;
            if (episode.number() != i + 1) {
                throw new IllegalArgumentException("Episodes must be numbered 1, 2, 3 and so on.");
            }
            if (!last && episode.cliffhanger().isEmpty()) {
                throw new IllegalArgumentException("Episode " + episode.number()
                        + " needs a cliffhanger, because another episode follows it.");
            }
        }
    }

    public EpisodePlan rewriteEpisode(UUID episodeId, String title, String summary, String cliffhanger) {
        if (episodes.stream().noneMatch(episode -> episode.id().equals(episodeId))) {
            throw new IllegalArgumentException("Episode " + episodeId + " is not part of this story.");
        }
        return new EpisodePlan(storyId, episodes.stream()
                .map(episode -> episode.id().equals(episodeId)
                        ? episode.rewrite(title, summary, cliffhanger)
                        : episode)
                .toList());
    }
}
