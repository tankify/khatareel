package com.kathareel.voice.application;

import com.kathareel.voice.domain.Speaker;
import com.kathareel.voice.domain.SpokenLine;
import java.util.List;
import java.util.UUID;

/** What this feature needs from the features before it. */
public interface EpisodeLines {

    /** The story that this episode belongs to. */
    UUID storyOf(UUID episodeId);

    /** The spoken lines of an episode in order. Each speaker has the same name in the whole series. */
    List<SpokenLine> linesOf(UUID episodeId);

    /** Everyone who speaks anywhere in the series, in the order they first speak. */
    List<Speaker> speakersOf(UUID storyId);
}
