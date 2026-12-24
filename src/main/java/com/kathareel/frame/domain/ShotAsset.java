package com.kathareel.frame.domain;

import java.util.List;
import java.util.UUID;

/** An asset, as this feature sees it. */
public record ShotAsset(UUID versionId, Kind kind, String name, List<String> aliases,
                        String label, String look, String picture, boolean locked) {

    public boolean isCalled(String text) {
        return aliases.stream().anyMatch(text.strip()::equalsIgnoreCase);
    }

    public enum Kind {
        CHARACTER,
        PLACE,
        PROP
    }
}
