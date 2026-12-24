package com.kathareel.video.application;

import com.kathareel.video.domain.EpisodeToCut;
import java.util.UUID;

/** What this feature needs from the features before it. */
public interface EpisodesToCut {

    /** @throws IllegalArgumentException if there is no such episode */
    EpisodeToCut find(UUID episodeId);
}
