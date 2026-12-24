package com.kathareel.episode.domain;

import java.util.UUID;

/** The story the creator picked, as this feature sees it. */
public record PickedStory(UUID id, String title, String logline, String body) {
}
