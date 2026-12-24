package com.kathareel.voice.domain;

import java.util.UUID;

/** A line that somebody says in a shot. */
public record SpokenLine(UUID shotId, int shotNumber, String speaker, String text) {
}
