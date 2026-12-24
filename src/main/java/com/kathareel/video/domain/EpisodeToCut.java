package com.kathareel.video.domain;

import java.util.List;
import java.util.UUID;

/**
 * An episode with its shots in order.
 *
 * @param last    true if no episode follows it
 * @param missing what must be finished first, in words for the creator; empty when everything is ready
 */
public record EpisodeToCut(UUID id, int number, String title, boolean last, List<ShotToCut> shots, String missing) {

    public EpisodeToCut {
        shots = List.copyOf(shots);
    }
}
