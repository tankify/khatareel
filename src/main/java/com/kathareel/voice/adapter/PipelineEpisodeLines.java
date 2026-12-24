package com.kathareel.voice.adapter;

import com.kathareel.asset.application.AssetRepository;
import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.screenplay.application.ScreenplayRepository;
import com.kathareel.voice.application.EpisodeLines;
import com.kathareel.voice.domain.Speaker;
import com.kathareel.voice.domain.SpokenLine;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Collects lines and speakers from the features before this one. */
public final class PipelineEpisodeLines implements EpisodeLines {

    private final EpisodeRepository episodes;
    private final ScreenplayRepository screenplays;
    private final AssetRepository assets;

    public PipelineEpisodeLines(EpisodeRepository episodes, ScreenplayRepository screenplays, AssetRepository assets) {
        this.episodes = episodes;
        this.screenplays = screenplays;
        this.assets = assets;
    }

    @Override
    public UUID storyOf(UUID episodeId) {
        return episodes.findByEpisode(episodeId)
                .orElseThrow(() -> new IllegalArgumentException("Episode " + episodeId + " was not found."))
                .storyId();
    }

    @Override
    public List<SpokenLine> linesOf(UUID episodeId) {
        return linesOf(episodeId, fullNames(storyOf(episodeId)));
    }

    @Override
    public List<Speaker> speakersOf(UUID storyId) {
        UnaryOperator<String> fullNames = fullNames(storyId);
        var cast = assets.findByStory(storyId).assets();
        return episodes.findByStory(storyId).stream()
                .flatMap(plan -> plan.episodes().stream())
                .flatMap(episode -> linesOf(episode.id(), fullNames).stream())
                .map(SpokenLine::speaker)
                .distinct()
                .map(name -> new Speaker(name, cast.stream()
                        .filter(asset -> asset.name().equals(name))
                        .map(asset -> asset.current().label() + ". " + asset.current().look())
                        .findFirst()
                        .orElse("")))
                .toList();
    }

    private List<SpokenLine> linesOf(UUID episodeId, UnaryOperator<String> fullNames) {
        return screenplays.findByEpisode(episodeId).stream()
                .flatMap(screenplay -> screenplay.scenes().stream())
                .flatMap(scene -> scene.shots().stream())
                .filter(shot -> !shot.line().isEmpty())
                .map(shot -> new SpokenLine(shot.id(), shot.number(), fullNames.apply(shot.speaker()), shot.line()))
                .toList();
    }

    /** "Sachin" and "Sachin Tendulkar" are one person, so they need one name to get one voice. */
    private UnaryOperator<String> fullNames(UUID storyId) {
        var characters = assets.findByStory(storyId).assets().stream()
                .filter(asset -> asset.type().name().equals("CHARACTER"))
                .toList();
        return name -> characters.stream()
                .filter(asset -> asset.isCalled(name))
                .map(asset -> asset.name())
                .findFirst()
                .orElse(name);
    }
}
