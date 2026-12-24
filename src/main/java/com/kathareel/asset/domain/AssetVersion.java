package com.kathareel.asset.domain;

import java.util.UUID;

/**
 * One version of how an asset looks.
 *
 * @param label   a few words that identify it in a picture, without any name: "the boy in the blue cap"
 * @param look    the full description
 * @param picture the name of the picture file, or empty while nothing is drawn
 * @param locked  approved by the creator; a locked version never changes
 */
public record AssetVersion(UUID id, int number, String label, String look, String picture, boolean locked) {

    public AssetVersion {
        label = requireText(label, "label");
        look = requireText(look, "look");
        picture = picture == null ? "" : picture;
        if (locked && picture.isEmpty()) {
            throw new IllegalArgumentException("Draw a picture before locking.");
        }
    }

    static AssetVersion first(String label, String look) {
        return new AssetVersion(UUID.randomUUID(), 1, label, look, "", false);
    }

    /** A new look needs a new picture. If this version is locked it stays as it is, and the next one starts. */
    AssetVersion edit(String newLabel, String newLook) {
        return locked
                ? new AssetVersion(UUID.randomUUID(), number + 1, newLabel, newLook, "", false)
                : new AssetVersion(id, number, newLabel, newLook, "", false);
    }

    AssetVersion withPicture(String newPicture) {
        if (locked) {
            throw new IllegalArgumentException("This look is locked. Edit it first to start a new version.");
        }
        return new AssetVersion(id, number, label, look, newPicture, false);
    }

    AssetVersion lock() {
        return new AssetVersion(id, number, label, look, picture, true);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("An asset needs a " + field + ".");
        }
        return value.strip();
    }
}
