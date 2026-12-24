package com.kathareel.asset.adapter;

import com.kathareel.asset.application.SeriesScripts;
import com.kathareel.asset.domain.SeriesScript;
import com.kathareel.asset.domain.SeriesScript.ScriptShot;
import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.screenplay.application.ScreenplayRepository;
import java.util.List;
import java.util.UUID;

/** Collects the shots of all episodes from the episode and screenplay features. */
public final class ScreenplaySeriesScripts implements SeriesScripts {

    private final EpisodeRepository episodes;
    private final ScreenplayRepository screenplays;

    public ScreenplaySeriesScripts(EpisodeRepository episodes, ScreenplayRepository screenplays) {
        this.episodes = episodes;
        this.screenplays = screenplays;
    }

    @Override
    public SeriesScript findByStory(UUID storyId) {
        var plan = episodes.findByStory(storyId)
                .orElseThrow(() -> new IllegalArgumentException("Write the episodes first."));
        List<ScriptShot> shots = plan.episodes().stream()
                .flatMap(episode -> shotsOf(episode.id(), episode.number()).stream())
                .toList();
        return new SeriesScript(storyId, shots);
    }

    private List<ScriptShot> shotsOf(UUID episodeId, int number) {
        var screenplay = screenplays.findByEpisode(episodeId).orElseThrow(() ->
                new IllegalArgumentException("Write the screenplay of episode " + number + " first."));
        return screenplay.scenes().stream()
                .flatMap(scene -> scene.shots().stream()
                        .map(shot -> new ScriptShot(number, scene.place(), shot.action(), shot.characters())))
                .toList();
    }
}
