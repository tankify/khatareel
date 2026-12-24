package com.kathareel.asset.application;

import com.kathareel.asset.domain.Asset;
import com.kathareel.asset.domain.AssetVersion;
import com.kathareel.tool.FileStore;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Use cases for one asset: edit its look, draw it, and lock it. */
public final class ChangeAsset {

    private final AssetRepository repository;
    private final AssetDesigner designer;
    private final FileStore pictures;

    public ChangeAsset(AssetRepository repository, AssetDesigner designer, FileStore pictures) {
        this.repository = repository;
        this.designer = designer;
        this.pictures = pictures;
    }

    public Asset edit(UUID assetId, String label, String look) {
        return save(find(assetId).edit(label, look));
    }

    /** Draws a new picture. Every call gives a different one, so the creator can choose. */
    public Asset draw(UUID assetId) {
        Asset asset = find(assetId);
        AssetVersion version = asset.current();
        if (version.locked()) {
            throw new IllegalArgumentException(asset.name() + " is locked. Edit it first to start a new version.");
        }
        byte[] png = designer.draw(asset, ThreadLocalRandom.current().nextInt(Integer.MAX_VALUE));

        Asset latest = find(assetId);
        if (!latest.current().id().equals(version.id()) || !latest.current().look().equals(version.look())) {
            throw new IllegalStateException("The look changed while it was being drawn. Draw it again.");
        }
        return save(latest.withPicture(pictures.save(png)));
    }

    public Asset lock(UUID assetId) {
        return save(find(assetId).lock());
    }

    private Asset find(UUID assetId) {
        return repository.find(assetId)
                .orElseThrow(() -> new IllegalArgumentException("Asset " + assetId + " was not found."));
    }

    private Asset save(Asset asset) {
        repository.saveVersion(asset);
        return asset;
    }
}
