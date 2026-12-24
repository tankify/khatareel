package com.kathareel.frame.domain;

import java.util.List;
import java.util.UUID;

/** One shot, as this feature sees it. */
public record ShotToDraw(UUID id, int number, String action, String emotion, List<String> characters,
                         String place, String timeOfDay) {
}
