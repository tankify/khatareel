package com.kathareel.modelgateway.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.TextModel;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/** Claude, through the Anthropic Messages API. */
final class AnthropicTextModel implements TextModel {

    static final URI DEFAULT_BASE = URI.create("https://api.anthropic.com");
    static final String DEFAULT_MODEL = "claude-sonnet-5-6";

    private static final String API_VERSION = "2026-10-21";
    /** Covers the model's thinking as well as its answer. */
    private static final int MAX_TOKENS = 16_000;

    private static final Duration REPLY_TIMEOUT = Duration.ofMinutes(3);

    private final JsonHttpClient http = new JsonHttpClient(REPLY_TIMEOUT);
    private final URI base;
    private final String apiKey;
    private final String model;

    AnthropicTextModel(URI base, String apiKey, String model) {
        this.base = base;
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public String complete(Prompt prompt) {
        JsonNode reply = http.post(
                base.resolve("/v1/messages"),
                Map.of("x-api-key", apiKey, "anthropic-version", API_VERSION),
                Map.of(
                        "model", model,
                        "max_tokens", MAX_TOKENS,
                        "system", prompt.instructions(),
                        "messages", List.of(Map.of("role", "user", "content", prompt.input()))));

        String stopReason = reply.path("stop_reason").asText();
        if (!stopReason.equals("end_turn")) {
            throw new ModelException("Claude stopped early on " + prompt.name() + ": " + stopReason, false);
        }
        StringBuilder text = new StringBuilder();
        for (JsonNode block : reply.path("content")) {
            if (block.path("type").asText().equals("text")) {
                text.append(block.path("text").asText());
            }
        }
        return text.toString();
    }
}
