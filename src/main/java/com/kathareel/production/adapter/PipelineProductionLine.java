package com.kathareel.production.adapter;

import com.kathareel.asset.application.AssetRepository;
import com.kathareel.asset.application.ChangeAsset;
import com.kathareel.asset.application.DesignAssets;
import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.episode.application.WriteEpisodes;
import com.kathareel.frame.application.DrawFrames;
import com.kathareel.production.application.ProductionLine;
import com.kathareel.screenplay.application.ScreenplayRepository;
import com.kathareel.screenplay.application.WriteScreenplay;
import com.kathareel.story.application.StoryRepository;
import com.kathareel.video.application.EpisodeCreator;
import com.kathareel.voice.application.RecordVoices;
import java.util.List;
import java.util.UUID;

/** Runs the use cases of all other features, one step at a time. */
public final class PipelineProductionLine implements ProductionLine {

    private final Repositories saved;
    private final UseCases work;

    public PipelineProductionLine(Repositories saved, UseCases work) {
        this.saved = saved;
        this.work = work;
    }

    @Override
    public UUID pickedStory(UUID batchId) {
        return saved.stories().find(batchId)
                .flatMap(batch -> batch.selectedStory())
                .orElseThrow(() -> new IllegalArgumentException("Pick a story first."))
                .id();
    }

    @Override
    public List<EpisodeRef> episodes(UUID batchId) {
        return saved.episodes().findByStory(pickedStory(batchId))
                .orElseGet(() -> work.writeEpisodes().forBatch(batchId))
                .episodes().stream()
                .map(episode -> new EpisodeRef(episode.id(), episode.number()))
                .toList();
    }

    @Override
    public List<EpisodeRef> savedEpisodes(UUID storyId) {
        return saved.episodes().findByStory(storyId).stream()
                .flatMap(plan -> plan.episodes().stream())
                .map(episode -> new EpisodeRef(episode.id(), episode.number()))
                .toList();
    }

    @Override
    public List<EpisodeProgress> progressOf(UUID storyId) {
        return savedEpisodes(storyId).stream().map(episode -> progressOfEpisode(episode.id())).toList();
    }

    private EpisodeProgress progressOfEpisode(UUID episodeId) {
        if (!hasScreenplay(episodeId)) {
            return new EpisodeProgress(episodeId, 0, 0, 0, 0, false);
        }
        int shots = (int) saved.screenplays().findByEpisode(episodeId).orElseThrow().shots().count();
        var voices = work.recordVoices().ofEpisode(episodeId);
        return new EpisodeProgress(episodeId, shots, shotsToDraw(episodeId).size(), voices.lines().size(),
                voices.missing().size(), !needsVideo(episodeId));
    }

    @Override
    public boolean hasScreenplay(UUID episodeId) {
        return saved.screenplays().findByEpisode(episodeId).isPresent();
    }

    @Override
    public void writeScreenplay(UUID episodeId) {
        work.writeScreenplay().forEpisode(episodeId);
    }

    @Override
    public List<Item> looksToDraw(UUID storyId) {
        return saved.assets().findByStory(storyId).assets().stream()
                .filter(asset -> asset.current().picture().isEmpty())
                .map(asset -> new Item(asset.id(), asset.name()))
                .toList();
    }

    @Override
    public void drawLook(UUID assetId) {
        work.changeAsset().draw(assetId);
    }

    @Override
    public List<Item> looksToFinish(UUID storyId) {
        return work.designAssets().ifNeeded(storyId).assets().stream()
                .filter(asset -> !asset.current().locked())
                .map(asset -> new Item(asset.id(), asset.name()))
                .toList();
    }

    @Override
    public void finishLook(UUID assetId) {
        var asset = saved.assets().find(assetId)
                .orElseThrow(() -> new IllegalArgumentException("Asset " + assetId + " was not found."));
        if (asset.current().locked()) {
            return;
        }
        if (asset.current().picture().isEmpty()) {
            work.changeAsset().draw(assetId);
        }
        work.changeAsset().lock(assetId);
    }

    @Override
    public List<Item> shotsToDraw(UUID episodeId) {
        List<UUID> ready = work.drawFrames().ofEpisode(episodeId).stream()
                .filter(frame -> frame.current())
                .map(frame -> frame.shotId())
                .toList();
        return saved.screenplays().findByEpisode(episodeId)
                .orElseThrow(() -> new IllegalArgumentException("Write the screenplay first."))
                .scenes().stream()
                .flatMap(scene -> scene.shots().stream())
                .filter(shot -> !ready.contains(shot.id()))
                .map(shot -> new Item(shot.id(), "shot " + shot.number()))
                .toList();
    }

    @Override
    public void drawShot(UUID episodeId, UUID shotId) {
        work.drawFrames().draw(episodeId, shotId);
    }

    @Override
    public List<Item> linesToRecord(UUID episodeId) {
        var voices = work.recordVoices().ofEpisode(episodeId);
        List<UUID> missing = voices.missing();
        return voices.lines().stream()
                .filter(line -> missing.contains(line.shotId()))
                .map(line -> new Item(line.shotId(), line.speaker() + " in shot " + line.shotNumber()))
                .toList();
    }

    @Override
    public void recordLine(UUID episodeId, UUID shotId) {
        work.recordVoices().record(episodeId, shotId);
    }

    @Override
    public boolean needsVideo(UUID episodeId) {
        return !work.episodeCreator().ofEpisode(episodeId).current();
    }

    @Override
    public void makeVideo(UUID episodeId, ClipCounter counter) {
        work.episodeCreator().make(episodeId, counter::clipReady);
    }

    @Override
    public int numberOf(UUID episodeId) {
        return saved.episodes().findByEpisode(episodeId).stream()
                .flatMap(plan -> plan.episodes().stream())
                .filter(episode -> episode.id().equals(episodeId))
                .map(episode -> episode.number())
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Episode " + episodeId + " was not found."));
    }

    /** Where the results of earlier steps are found. */
    public record Repositories(StoryRepository stories, EpisodeRepository episodes, ScreenplayRepository screenplays,
                               AssetRepository assets) {
    }

    /** What does the work of each step. */
    public record UseCases(WriteEpisodes writeEpisodes, WriteScreenplay writeScreenplay, DesignAssets designAssets,
                           ChangeAsset changeAsset, DrawFrames drawFrames, RecordVoices recordVoices,
                           EpisodeCreator episodeCreator) {
    }
}
