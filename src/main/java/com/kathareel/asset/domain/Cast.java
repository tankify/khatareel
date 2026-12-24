package com.kathareel.asset.domain;

import java.util.List;
import java.util.UUID;

/** Every asset of one story. */
public record Cast(UUID storyId, List<Asset> assets) {

    public Cast {
        assets = List.copyOf(assets);
    }

    /**
     * Used when the screenplay changed. Assets that are still needed keep their approved look,
     * new ones are added, and the rest are dropped.
     */
    public Cast updateTo(Cast designed) {
        return new Cast(storyId, designed.assets().stream().map(this::keepExisting).toList());
    }

    /** Does everyone and every place in the script have an asset? */
    public boolean covers(SeriesScript script) {
        return script.characters().stream().allMatch(name -> has(AssetType.CHARACTER, name))
                && script.places().stream().allMatch(name -> has(AssetType.PLACE, name));
    }

    private boolean has(AssetType type, String name) {
        return assets.stream().anyMatch(asset -> asset.type() == type && asset.isCalled(name));
    }

    private Asset keepExisting(Asset designed) {
        return assets.stream()
                .filter(existing -> existing.type() == designed.type())
                .filter(existing -> existing.isCalled(designed.name()) || designed.isCalled(existing.name()))
                .findFirst()
                .map(existing -> new Asset(existing.id(), existing.type(), existing.name(),
                        designed.aliases(), existing.current()))
                .orElse(designed);
    }
}
