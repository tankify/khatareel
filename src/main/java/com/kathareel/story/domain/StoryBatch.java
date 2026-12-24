package com.kathareel.story.domain;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * All the safe stories written for one idea, best first.
 *
 * @param selectedStoryId the story the creator picked, or null while nothing is picked
 */
public record StoryBatch(UUID id, Idea idea, List<ScoredStory> stories, UUID selectedStoryId) {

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
        return new StoryBatch(UUID.randomUUID(), idea, ranked, null);
    }

    public Optional<Story> selectedStory() {
        return stories.stream()
                .map(ScoredStory::story)
                .filter(story -> story.id().equals(selectedStoryId))
                .findFirst();
    }

    public StoryBatch select(UUID storyId) {
        boolean known = stories.stream().anyMatch(candidate -> candidate.story().id().equals(storyId));
        if (!known) {
            throw new IllegalArgumentException("Story " + storyId + " is not in this batch.");
        }
        return new StoryBatch(id, idea, stories, storyId);
    }
}
