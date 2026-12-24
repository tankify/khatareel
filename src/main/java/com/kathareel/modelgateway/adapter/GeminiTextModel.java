package com.kathareel.modelgateway.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.TextModel;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/** Google Gemini, through the generateContent API. */
final class GeminiTextModel implements TextModel {

    static final URI DEFAULT_BASE = URI.create("https://generativelanguage.googleapis.com");
    /** Models with a free tier, best first. See https://ai.google.dev/gemini-api/docs/pricing */
    static final List<String> FREE_MODELS =
            List.of("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-3.1-flash-lite");

    /** Short, because another free model can answer when this one is overloaded. */
    private static final Duration REPLY_TIMEOUT = Duration.ofSeconds(60);

    private final JsonHttpClient http = new JsonHttpClient(REPLY_TIMEOUT);
    private final URI base;
    private final String apiKey;
    private final String model;

    GeminiTextModel(URI base, String apiKey, String model) {
        this.base = base;
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public String complete(Prompt prompt) {
        JsonNode reply = http.post(
                base.resolve("/v1beta/models/" + model + ":generateContent"),
                Map.of("x-goog-api-key", apiKey),
                Map.of(
                        "system_instruction", Map.of("parts", List.of(Map.of("text", prompt.instructions()))),
                        "contents", List.of(Map.of(
                                "role", "user",
                                "parts", List.of(Map.of("text", prompt.input())))),
                        "generationConfig", Map.of("responseMimeType", "application/json")));

        JsonNode candidate = reply.path("candidates").path(0);
        String finishReason = candidate.path("finishReason").asText("no answer");
        if (!finishReason.equals("STOP")) {
            throw new ModelException("Gemini stopped early on " + prompt.name() + ": " + finishReason, false);
        }
        StringBuilder text = new StringBuilder();
        for (JsonNode part : candidate.path("content").path("parts")) {
            boolean isThinking = part.path("thought").asBoolean(false);
            if (!isThinking) {
                text.append(part.path("text").asText());
            }
        }
        return text.toString();
    }
}
