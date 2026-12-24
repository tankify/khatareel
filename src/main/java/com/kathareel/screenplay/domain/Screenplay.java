package com.kathareel.screenplay.domain;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** One episode as scenes and shots. Shots are numbered through the whole episode. */
public record Screenplay(UUID episodeId, List<Scene> scenes) {

    public Screenplay {
        scenes = List.copyOf(scenes);
        if (scenes.isEmpty()) {
            throw new IllegalArgumentException("A screenplay needs at least one scene.");
        }
    }

    public int totalSeconds() {
        return shots().mapToInt(Shot::seconds).sum();
    }

    /**
     * Makes shots a second longer or shorter until the total is in range. Models are good at stories
     * and poor at sums, so the code does the sums. No line is ever cut short.
     */
    public Screenplay fitTo(int minTotal, int maxTotal) {
        Screenplay fitted = this;
        while (fitted.totalSeconds() > maxTotal) {
            Shot longest = fitted.shots().filter(Shot::canBeShorter).max(Comparator.comparingInt(Shot::seconds))
                    .orElseThrow(() -> new IllegalArgumentException("The episode is too long. It must fit in "
                            + maxTotal + " seconds. Use fewer shots or shorter lines."));
            fitted = fitted.changeSeconds(longest, -1);
        }
        while (fitted.totalSeconds() < minTotal) {
            Shot shortest = fitted.shots().filter(Shot::canBeLonger).min(Comparator.comparingInt(Shot::seconds))
                    .orElseThrow(() -> new IllegalArgumentException("The episode is too short. It must last at least "
                            + minTotal + " seconds. Add more shots."));
            fitted = fitted.changeSeconds(shortest, 1);
        }
        return fitted;
    }

    public Optional<Shot> findShot(UUID shotId) {
        return shots().filter(shot -> shot.id().equals(shotId)).findFirst();
    }

    /** Swaps in the new version of a shot, found by its ID. */
    public Screenplay replaceShot(Shot newShot) {
        UnaryOperator<Shot> swap = shot -> shot.id().equals(newShot.id()) ? newShot : shot;
        return new Screenplay(episodeId, scenes.stream().map(scene -> scene.changeShots(swap)).toList());
    }

    private Screenplay changeSeconds(Shot shot, int change) {
        return replaceShot(shot.withSeconds(shot.seconds() + change));
    }

    /** All shots of the episode in order. */
    public Stream<Shot> shots() {
        return scenes.stream().flatMap(scene -> scene.shots().stream());
    }
}
