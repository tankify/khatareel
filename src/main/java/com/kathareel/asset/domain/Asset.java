package com.kathareel.asset.domain;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * A character, place or prop that must look the same in every picture.
 *
 * @param aliases every way the screenplay writes the name, such as "Sachin" for "Sachin Tendulkar"
 * @param current the newest version of its look
 */
public record Asset(UUID id, AssetType type, String name, List<String> aliases, AssetVersion current) {

    public Asset {
        if (type == null || name == null || name.isBlank()) {
            throw new IllegalArgumentException("Every asset needs a type and a name.");
        }
        String cleanName = name.strip();
        name = cleanName;
        aliases = Stream.concat(Stream.of(cleanName), aliases == null ? Stream.empty() : aliases.stream())
                .map(String::strip)
                .filter(alias -> !alias.isEmpty())
                .distinct()
                .toList();
    }

    public static Asset create(AssetType type, String name, List<String> aliases, String label, String look) {
        return new Asset(UUID.randomUUID(), type, name, aliases, AssetVersion.first(label, look));
    }

    public boolean isCalled(String text) {
        return aliases.stream().anyMatch(text.strip()::equalsIgnoreCase);
    }

    public Asset edit(String label, String look) {
        return withVersion(current.edit(label, look));
    }

    public Asset withPicture(String picture) {
        return withVersion(current.withPicture(picture));
    }

    public Asset lock() {
        return withVersion(current.lock());
    }

    private Asset withVersion(AssetVersion version) {
        return new Asset(id, type, name, aliases, version);
    }
}
