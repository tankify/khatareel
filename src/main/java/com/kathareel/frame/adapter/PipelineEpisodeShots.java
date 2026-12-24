package com.kathareel.frame.adapter;

import com.kathareel.asset.application.AssetRepository;
import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.frame.application.EpisodeShots;
import com.kathareel.frame.domain.ShotAsset;
import com.kathareel.frame.domain.ShotToDraw;
import com.kathareel.screenplay.application.ScreenplayRepository;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** Collects shots and assets from the features before this one. */
public final class PipelineEpisodeShots implements EpisodeShots {

    private final EpisodeRepository episodes;
    private final ScreenplayRepository screenplays;
    private final AssetRepository assets;

    public PipelineEpisodeShots(EpisodeRepository episodes, ScreenplayRepository screenplays, AssetRepository assets) {
        this.episodes = episodes;
        this.screenplays = screenplays;
        this.assets = assets;
    }

    @Override
    public List<ShotToDraw> shotsOf(UUID episodeId) {
        return screenplays.findByEpisode(episodeId).stream()
                .flatMap(screenplay -> screenplay.scenes().stream())
                .flatMap(scene -> scene.shots().stream()
                        .map(shot -> new ShotToDraw(shot.id(), shot.number(), shot.action(), shot.emotion(),
                                shot.characters(), scene.place(), scene.timeOfDay())))
                .toList();
    }

    @Override
    public List<ShotAsset> assetsFor(UUID episodeId) {
        return episodes.findByEpisode(episodeId).stream()
                .flatMap(plan -> assetsOf(plan.storyId()))
                .toList();
    }

    private Stream<ShotAsset> assetsOf(UUID storyId) {
        return assets.findByStory(storyId).assets().stream()
                .map(asset -> new ShotAsset(asset.current().id(), ShotAsset.Kind.valueOf(asset.type().name()),
                        asset.name(), asset.aliases(), asset.current().label(), asset.current().look(),
                        asset.current().picture(), asset.current().locked()));
    }
}
