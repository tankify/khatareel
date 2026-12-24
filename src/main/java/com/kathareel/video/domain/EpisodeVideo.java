package com.kathareel.video.domain;

import java.util.UUID;

/**
 * The finished video of an episode.
 *
 * @param fingerprint a short code for the exact plan it was made from
 */
public record EpisodeVideo(UUID episodeId, String file, int milliseconds, String fingerprint) {
}
