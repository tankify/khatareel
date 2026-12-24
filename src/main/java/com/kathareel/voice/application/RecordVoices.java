package com.kathareel.voice.application;

import com.kathareel.voice.domain.Recording;
import com.kathareel.voice.domain.SpokenLine;
import com.kathareel.voice.domain.Voice;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Use cases for the voices of an episode. Lines are spoken one by one, so work can stop and go on at any line. */
public final class RecordVoices {

    private static final System.Logger LOG = System.getLogger(RecordVoices.class.getName());

    private final EpisodeLines episodeLines;
    private final VoiceAgent agent;
    private final VoiceRepository repository;

    public RecordVoices(EpisodeLines episodeLines, VoiceAgent agent, VoiceRepository repository) {
        this.episodeLines = episodeLines;
        this.agent = agent;
        this.repository = repository;
    }

    public RecordingStatus record(UUID episodeId, UUID shotId) {
        SpokenLine line = episodeLines.linesOf(episodeId).stream()
                .filter(each -> each.shotId().equals(shotId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Nobody speaks in this shot."));
        String voiceId = rolesOf(episodeLines.storyOf(episodeId)).get(line.speaker());
        LOG.log(System.Logger.Level.INFO, "Recording the line of shot {0} with voice {1}",
                line.shotNumber(), voiceId);
        Recording recording = agent.record(line, voiceId);
        repository.save(recording);
        return new RecordingStatus(shotId, recording.audio(), recording.milliseconds(), true);
    }

    /** Gives a speaker another voice in the whole series. Their old recordings are then out of date. */
    public EpisodeVoices changeVoice(UUID episodeId, String speaker, String voiceId) {
        UUID storyId = episodeLines.storyOf(episodeId);
        Voice voice = agent.voice(voiceId);
        Map<String, String> roles = rolesOf(storyId);
        if (!roles.containsKey(speaker)) {
            throw new IllegalArgumentException(speaker + " does not speak in this story.");
        }
        roles.put(speaker, voice.id());
        repository.saveRoles(storyId, roles);
        return ofEpisode(episodeId);
    }

    public EpisodeVoices ofEpisode(UUID episodeId) {
        Map<String, String> roles = rolesOf(episodeLines.storyOf(episodeId));
        List<SpokenLine> lines = episodeLines.linesOf(episodeId);
        List<Recording> recordings = repository.findByShots(lines.stream().map(SpokenLine::shotId).toList());
        List<RecordingStatus> statuses = lines.stream()
                .flatMap(line -> recordings.stream()
                        .filter(recording -> recording.shotId().equals(line.shotId()))
                        .map(recording -> new RecordingStatus(line.shotId(), recording.audio(),
                                recording.milliseconds(), recording.matches(line, roles.get(line.speaker())))))
                .toList();
        return new EpisodeVoices(roles, lines, statuses, agent.voices());
    }

    private Map<String, String> rolesOf(UUID storyId) {
        Map<String, String> given = repository.findRoles(storyId);
        Map<String, String> roles = agent.cast(episodeLines.speakersOf(storyId), given);
        if (!roles.equals(given)) {
            repository.saveRoles(storyId, roles);
        }
        return roles;
    }

    /**
     * @param roles      the voice ID of each speaker
     * @param recordings only the lines that were recorded
     * @param voices     the voices to choose from
     */
    public record EpisodeVoices(Map<String, String> roles, List<SpokenLine> lines, List<RecordingStatus> recordings,
                                List<Voice> voices) {

        /** The lines without a recording that fits. */
        public List<UUID> missing() {
            return lines.stream()
                    .map(SpokenLine::shotId)
                    .filter(shotId -> recordings.stream()
                            .noneMatch(each -> each.shotId().equals(shotId) && each.current()))
                    .toList();
        }
    }

    /** @param current false when the words or the voice changed after the recording */
    public record RecordingStatus(UUID shotId, String audio, int milliseconds, boolean current) {
    }
}
