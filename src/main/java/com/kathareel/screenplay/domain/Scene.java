package com.kathareel.screenplay.domain;

import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Shots that happen in one place at one time. */
public record Scene(UUID id, int number, String place, String timeOfDay, List<Shot> shots) {

    public Scene {
        shots = List.copyOf(shots);
        if (place == null || place.isBlank()) {
            throw new IllegalArgumentException("Scene " + number + " needs a place.");
        }
        if (shots.isEmpty()) {
            throw new IllegalArgumentException("Scene " + number + " needs at least one shot.");
        }
        timeOfDay = timeOfDay == null ? "" : timeOfDay.strip();
    }

    Scene changeShots(UnaryOperator<Shot> change) {
        return new Scene(id, number, place, timeOfDay, shots.stream().map(change).toList());
    }
}
