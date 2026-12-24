package com.kathareel.video.adapter;

import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.frame.application.DrawFrames;
import com.kathareel.frame.application.DrawFrames.FrameStatus;
import com.kathareel.screenplay.application.ScreenplayRepository;
import com.kathareel.video.application.EpisodesToCut;
import com.kathareel.video.domain.EpisodeToCut;
import com.kathareel.video.domain.ShotToCut;
import com.kathareel.voice.application.RecordVoices;
import com.kathareel.voice.application.RecordVoices.RecordingStatus;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Collects shots, pictures and voices from the features before this one. */
public final class PipelineEpisodesToCut implements EpisodesToCut {

    private final EpisodeRepository episodes;
    private final ScreenplayRepository screenplays;
    private final DrawFrames drawFrames;
    private final RecordVoices recordVoices;

    public PipelineEpisodesToCut(EpisodeRepository episodes, ScreenplayRepository screenplays, DrawFrames drawFrames,
                                 RecordVoices recordVoices) {
        this.episodes = episodes;
        this.screenplays = screenplays;
        this.drawFrames = drawFrames;
        this.recordVoices = recordVoices;
    }

    @Override
    public EpisodeToCut find(UUID episodeId) {
        var all = episodes.findByEpisode(episodeId)
                .orElseThrow(() -> new IllegalArgumentException("Episode " + episodeId + " was not found."))
                .episodes();
        var episode = all.stream().filter(each -> each.id().equals(episodeId)).findFirst().orElseThrow();
        boolean last = episode.number() == all.size();

        Map<UUID, FrameStatus> pictures = drawFrames.ofEpisode(episodeId).stream()
                .collect(Collectors.toMap(FrameStatus::shotId, Function.identity()));
        Map<UUID, RecordingStatus> sounds = recordVoices.ofEpisode(episodeId).recordings().stream()
                .collect(Collectors.toMap(RecordingStatus::shotId, Function.identity()));

        var shots = screenplays.findByEpisode(episodeId).stream()
                .flatMap(screenplay -> screenplay.scenes().stream())
                .flatMap(scene -> scene.shots().stream())
                .toList();
        List<Integer> noPicture = shots.stream()
                .filter(shot -> !pictures.containsKey(shot.id()) || !pictures.get(shot.id()).current())
                .map(shot -> shot.number())
                .toList();
        List<Integer> noVoice = shots.stream()
                .filter(shot -> !shot.line().isEmpty())
                .filter(shot -> !sounds.containsKey(shot.id()) || !sounds.get(shot.id()).current())
                .map(shot -> shot.number())
                .toList();
        String missing = explain(shots.isEmpty(), noPicture, noVoice);

        List<ShotToCut> ready = missing.isEmpty() ? shots.stream()
                .map(shot -> toCut(shot.number(), shot.line(), shot.seconds(), pictures.get(shot.id()),
                        shot.line().isEmpty() ? null : sounds.get(shot.id())))
                .toList() : List.of();
        return new EpisodeToCut(episodeId, episode.number(), episode.title(), last, ready, missing);
    }

    private static ShotToCut toCut(int number, String line, int seconds, FrameStatus picture, RecordingStatus sound) {
        return new ShotToCut(number, picture.picture(), sound == null ? "" : sound.audio(),
                sound == null ? 0 : sound.milliseconds(), line, seconds);
    }

    private static String explain(boolean noShots, List<Integer> noPicture, List<Integer> noVoice) {
        if (noShots) {
            return "Write the screenplay first.";
        }
        if (!noPicture.isEmpty()) {
            return "These shots need a picture first: " + join(noPicture) + ".";
        }
        return noVoice.isEmpty() ? "" : "These shots need a voice first: " + join(noVoice) + ".";
    }

    private static String join(List<Integer> numbers) {
        return numbers.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }
}
