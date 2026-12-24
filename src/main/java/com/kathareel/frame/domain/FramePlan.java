package com.kathareel.frame.domain;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** What to draw for one shot: the text, and the reference pictures in the order the text names them. */
public record FramePlan(String prompt, List<ShotAsset> references) {

    public FramePlan {
        references = List.copyOf(references);
    }

    public Set<UUID> assetVersionIds() {
        return references.stream().map(ShotAsset::versionId).collect(Collectors.toSet());
    }
}
