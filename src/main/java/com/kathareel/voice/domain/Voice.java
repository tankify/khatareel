package com.kathareel.voice.domain;

import java.util.List;

/**
 * One voice that a character can have.
 *
 * @param id          saved in the database, so never change it
 * @param description what a creator reads in the list
 * @param model       the name of the voice inside the speech model
 * @param language    the pronunciation the speech model uses
 * @param pitch       above 1 sounds younger, below 1 sounds deeper
 */
public record Voice(String id, String description, List<Kind> suits, String model, String language, double pitch) {

    public Voice {
        suits = List.copyOf(suits);
    }

    /** What kind of speaker a voice fits. */
    public enum Kind {
        NARRATOR,
        BOY,
        GIRL,
        MAN,
        WOMAN,
        OLD_MAN,
        OLD_WOMAN
    }
}
