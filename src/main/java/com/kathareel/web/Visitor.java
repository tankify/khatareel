package com.kathareel.web;

import java.util.UUID;

/** The person behind a request. */
public record Visitor(UUID id, String name, Role role) {
}
