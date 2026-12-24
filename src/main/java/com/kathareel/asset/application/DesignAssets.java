package com.kathareel.asset.application;

import com.kathareel.asset.domain.Cast;
import com.kathareel.asset.domain.SeriesScript;
import java.util.UUID;

/** Use case: find everything in the story that needs a fixed look. Running it again keeps approved looks. */
public final class DesignAssets {

    private static final System.Logger LOG = System.getLogger(DesignAssets.class.getName());

    private final SeriesScripts scripts;
    private final AssetDesigner designer;
    private final AssetRepository repository;

    public DesignAssets(SeriesScripts scripts, AssetDesigner designer, AssetRepository repository) {
        this.scripts = scripts;
        this.designer = designer;
        this.repository = repository;
    }

    public Cast forStory(UUID storyId) {
        SeriesScript script = scripts.findByStory(storyId);
        LOG.log(System.Logger.Level.INFO, "Designing assets for {0} shots", script.shots().size());
        Cast cast = repository.findByStory(storyId).updateTo(designer.design(script));
        repository.save(cast);
        LOG.log(System.Logger.Level.INFO, "Saved {0} assets", cast.assets().size());
        return cast;
    }

    /** Reads the story again only when somebody or some place in it has no look yet. */
    public Cast ifNeeded(UUID storyId) {
        Cast cast = repository.findByStory(storyId);
        return cast.covers(scripts.findByStory(storyId)) ? cast : forStory(storyId);
    }
}
