package com.kathareel.voice.application;

import com.kathareel.voice.domain.Recording;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Where voices and recordings are recorded. The sound files are kept elsewhere. */
public interface VoiceRepository {

    /** The voice ID of each speaker of the story. */
    Map<String, String> findRoles(UUID storyId);

    void saveRoles(UUID storyId, Map<String, String> voiceIdBySpeaker);

    /** Saves the recording as the shot's only one. */
    void save(Recording recording);

    List<Recording> findByShots(List<UUID> shotIds);
}
