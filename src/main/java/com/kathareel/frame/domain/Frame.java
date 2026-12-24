package com.kathareel.frame.domain;

import java.util.Set;
import java.util.UUID;

/**
 * The picture of one shot, with everything needed to know if it is still right.
 *
 * @param prompt          the text it was drawn from
 * @param assetVersionIds the exact asset versions used as references
 */
public record Frame(UUID shotId, String picture, String prompt, long seed, Set<UUID> assetVersionIds) {

    public Frame {
        assetVersionIds = Set.copyOf(assetVersionIds);
    }

    /** False when the shot or one of its assets changed after this picture was drawn. */
    public boolean matches(FramePlan plan) {
        return prompt.equals(plan.prompt()) && assetVersionIds.equals(plan.assetVersionIds());
    }
}
