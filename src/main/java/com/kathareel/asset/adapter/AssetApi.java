package com.kathareel.asset.adapter;

import com.kathareel.asset.application.AssetRepository;
import com.kathareel.asset.application.ChangeAsset;
import com.kathareel.asset.application.DesignAssets;
import com.kathareel.asset.domain.Asset;
import com.kathareel.asset.domain.Cast;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import java.util.List;
import java.util.UUID;

/** Offers the asset use cases to the web screen. */
public final class AssetApi implements WebFeature {

    private final DesignAssets designAssets;
    private final ChangeAsset changeAsset;
    private final AssetRepository repository;

    public AssetApi(DesignAssets designAssets, ChangeAsset changeAsset, AssetRepository repository) {
        this.designAssets = designAssets;
        this.changeAsset = changeAsset;
        this.repository = repository;
    }

    @Override
    public void addTo(WebServer server) {
        server.getById("/api/assets", "storyId", storyId -> views(repository.findByStory(storyId)));
        server.post("/api/assets/design", DesignRequest.class,
                request -> views(designAssets.forStory(requireId(request.storyId(), "storyId"))));
        server.post("/api/assets/edit", EditRequest.class, request -> AssetView.of(changeAsset.edit(
                requireId(request.assetId(), "assetId"), request.label(), request.look())));
        server.post("/api/assets/draw", AssetRequest.class,
                request -> AssetView.of(changeAsset.draw(requireId(request.assetId(), "assetId"))));
        server.post("/api/assets/lock", AssetRequest.class,
                request -> AssetView.of(changeAsset.lock(requireId(request.assetId(), "assetId"))));
    }

    private static List<AssetView> views(Cast cast) {
        return cast.assets().stream().map(AssetView::of).toList();
    }

    private static UUID requireId(UUID id, String name) {
        if (id == null) {
            throw new IllegalArgumentException("The request needs a " + name + ".");
        }
        return id;
    }

    record DesignRequest(UUID storyId) {
    }

    record AssetRequest(UUID assetId) {
    }

    record EditRequest(UUID assetId, String label, String look) {
    }

    record AssetView(UUID id, String type, String name, int version, String label, String look,
                     String picture, boolean locked) {

        static AssetView of(Asset asset) {
            return new AssetView(asset.id(), asset.type().name(), asset.name(), asset.current().number(),
                    asset.current().label(), asset.current().look(), asset.current().picture(),
                    asset.current().locked());
        }
    }
}
