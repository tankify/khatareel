package com.kathareel.asset.application;

import com.kathareel.asset.domain.Asset;
import com.kathareel.asset.domain.Cast;
import java.util.Optional;
import java.util.UUID;

/** Where assets are kept. Older versions of a look are never deleted while the asset exists. */
public interface AssetRepository {

    /** Saves the cast. Assets that are no longer in it are removed. */
    void save(Cast cast);

    /** Saves the current version of one asset that already exists. */
    void saveVersion(Asset asset);

    /** All assets of the story; no assets if none were designed yet. */
    Cast findByStory(UUID storyId);

    Optional<Asset> find(UUID assetId);
}
