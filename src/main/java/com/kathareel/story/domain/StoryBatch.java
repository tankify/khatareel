package com.kathareel.story.domain;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** All the safe stories written for one idea, best first. */
public record StoryBatch(UUID id, Idea idea, List<ScoredStory> stories) {

    public StoryBatch {
        stories = List.copyOf(stories);
    }

    public static StoryBatch rank(Idea idea, List<ScoredStory> candidates) {
        List<ScoredStory> ranked = candidates.stream()
                .filter(candidate -> candidate.score().safe())
                .sorted(Comparator.comparingDouble((ScoredStory candidate) -> candidate.score().average()).reversed())
                .toList();
        if (ranked.isEmpty()) {
            throw new IllegalStateException("The judge marked every story as unsafe. Try a different idea.");
        }
        return new StoryBatch(UUID.randomUUID(), idea, ranked);
    }
}
