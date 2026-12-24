package com.kathareel.asset.application;

import com.kathareel.asset.domain.SeriesScript;
import java.util.UUID;

/** What this feature needs from the episode and screenplay features. */
public interface SeriesScripts {

    /** @throws IllegalArgumentException if an episode has no screenplay yet */
    SeriesScript findByStory(UUID storyId);
}
