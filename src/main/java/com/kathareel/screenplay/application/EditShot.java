package com.kathareel.screenplay.application;

import com.kathareel.screenplay.domain.Screenplay;
import com.kathareel.screenplay.domain.Shot;
import java.util.UUID;

/** Use case: the creator changes one shot. */
public final class EditShot {

    private final ScreenplayRepository repository;

    public EditShot(ScreenplayRepository repository) {
        this.repository = repository;
    }

    public Screenplay edit(UUID episodeId, UUID shotId, Change change) {
        Screenplay screenplay = repository.findByEpisode(episodeId)
                .orElseThrow(() -> new IllegalArgumentException("This episode has no screenplay yet."));
        Shot old = screenplay.findShot(shotId)
                .orElseThrow(() -> new IllegalArgumentException("Shot " + shotId + " is not in this episode."));
        Shot edited = new Shot(old.id(), old.number(), change.action(), old.characters(),
                change.speaker(), change.line(), change.emotion(), change.seconds());
        Screenplay updated = screenplay.replaceShot(edited);
        repository.save(updated);
        return updated;
    }

    public record Change(String action, String speaker, String line, String emotion, int seconds) {
    }
}
