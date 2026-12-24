package com.kathareel.asset.domain;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** The shots of all episodes of one story, as this feature sees them. */
public record SeriesScript(UUID storyId, List<ScriptShot> shots) {

    public List<String> characters() {
        return distinct(shots.stream().flatMap(shot -> shot.characters().stream()));
    }

    public List<String> places() {
        return distinct(shots.stream().map(ScriptShot::place));
    }

    private static List<String> distinct(Stream<String> names) {
        return names.map(String::strip).distinct().toList();
    }

    public record ScriptShot(int episode, String place, String action, List<String> characters) {
    }
}
