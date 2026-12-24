package com.kathareel.frame.application;

import com.kathareel.frame.domain.ShotAsset;
import com.kathareel.frame.domain.ShotToDraw;
import java.util.List;
import java.util.UUID;

/** What this feature needs from the features before it. */
public interface EpisodeShots {

    /** The shots of an episode in order; none if it has no screenplay. */
    List<ShotToDraw> shotsOf(UUID episodeId);

    /** All assets of the story that this episode belongs to. */
    List<ShotAsset> assetsFor(UUID episodeId);
}
