package com.kathareel.voice.adapter;

import com.kathareel.tool.FileStore;
import com.kathareel.voice.application.RecordVoices;
import com.kathareel.voice.application.RecordVoices.EpisodeVoices;
import com.kathareel.voice.application.RecordVoices.RecordingStatus;
import com.kathareel.voice.domain.Voice;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Offers voices and recordings to the web screen. */
public final class VoiceApi implements WebFeature {

    private final RecordVoices recordVoices;
    private final FileStore sounds;

    public VoiceApi(RecordVoices recordVoices, FileStore sounds) {
        this.recordVoices = recordVoices;
        this.sounds = sounds;
    }

    @Override
    public void addTo(WebServer server) {
        server.getById("/api/voices", "episodeId", episodeId -> VoicesView.of(recordVoices.ofEpisode(episodeId)));
        server.post("/api/voices/record", RecordRequest.class, request -> recordVoices.record(
                requireId(request.episodeId(), "episodeId"), requireId(request.shotId(), "shotId")));
        server.post("/api/voices/change", ChangeRequest.class, request -> VoicesView.of(recordVoices.changeVoice(
                requireId(request.episodeId(), "episodeId"), request.speaker(), request.voiceId())));
        server.getFile("/api/sounds", "audio/wav", sounds::locate);
    }

    private static UUID requireId(UUID id, String name) {
        if (id == null) {
            throw new IllegalArgumentException("The request needs a " + name + ".");
        }
        return id;
    }

    record RecordRequest(UUID episodeId, UUID shotId) {
    }

    record ChangeRequest(UUID episodeId, String speaker, String voiceId) {
    }

    record VoicesView(List<RoleView> roles, List<LineView> lines, List<VoiceView> voices) {

        static VoicesView of(EpisodeVoices episode) {
            Map<String, String> roles = episode.roles();
            return new VoicesView(
                    roles.keySet().stream()
                            .filter(name -> episode.lines().stream().anyMatch(line -> line.speaker().equals(name)))
                            .map(name -> new RoleView(name, roles.get(name)))
                            .toList(),
                    episode.lines().stream()
                            .map(line -> new LineView(line.shotId(), line.shotNumber(), line.speaker(), line.text(),
                                    episode.recordings().stream()
                                            .filter(recording -> recording.shotId().equals(line.shotId()))
                                            .findFirst()
                                            .orElse(null)))
                            .toList(),
                    episode.voices().stream().map(VoiceView::of).toList());
        }
    }

    record RoleView(String speaker, String voiceId) {
    }

    /** @param recording null while the line is not recorded */
    record LineView(UUID shotId, int shotNumber, String speaker, String text, RecordingStatus recording) {
    }

    record VoiceView(String id, String description) {

        static VoiceView of(Voice voice) {
            return new VoiceView(voice.id(), voice.description());
        }
    }
}
