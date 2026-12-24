package com.kathareel.voice.application;

import com.kathareel.tool.FileStore;
import com.kathareel.voice.domain.Recording;
import com.kathareel.voice.domain.Speaker;
import com.kathareel.voice.domain.SpokenLine;
import com.kathareel.voice.domain.Voice;
import com.kathareel.voice.domain.VoiceLibrary;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Agent that gives every speaker a voice of their own and speaks the lines. */
public final class VoiceAgent {

    private final VoiceLibrary library;
    private final SpeechModel speechModel;
    private final FileStore sounds;

    public VoiceAgent(VoiceLibrary library, SpeechModel speechModel, FileStore sounds) {
        this.library = library;
        this.speechModel = speechModel;
        this.sounds = sounds;
    }

    public List<Voice> voices() {
        return library.all();
    }

    public Voice voice(String id) {
        return library.get(id);
    }

    /**
     * Chooses a voice for everyone who has none. Voices that were given earlier stay, so a character sounds the
     * same in every episode.
     *
     * @param given the voice IDs so far, by speaker
     */
    public Map<String, String> cast(List<Speaker> speakers, Map<String, String> given) {
        Map<String, String> roles = new LinkedHashMap<>();
        given.forEach((speaker, voiceId) -> {
            if (library.has(voiceId)) { // after a change of language, the old voices no longer fit
                roles.put(speaker, voiceId);
            }
        });
        for (Speaker speaker : speakers) {
            if (!roles.containsKey(speaker.name())) {
                roles.put(speaker.name(), library.choose(speaker.kind(), roles.values()).id());
            }
        }
        return roles;
    }

    public Recording record(SpokenLine line, String voiceId) {
        byte[] wav = speechModel.speak(line.text(), library.get(voiceId));
        int milliseconds = WavLength.milliseconds(wav);
        return new Recording(line.shotId(), sounds.save(wav), milliseconds, line.text(), voiceId);
    }
}
