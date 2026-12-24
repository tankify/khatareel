package com.kathareel.modelgateway.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Asks a text model for JSON and turns the answer into a Java record. */
public final class JsonModel {

    private final ObjectMapper json = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private final TextModel model;

    public JsonModel(TextModel model) {
        this.model = model;
    }

    public <T> T ask(Prompt prompt, Class<T> replyType) {
        String reply = model.complete(prompt);
        try {
            return json.readValue(onlyJson(prompt, reply), replyType);
        } catch (JsonProcessingException e) {
            throw new ModelException(
                    "The reply to " + prompt.name() + " did not have the expected shape: " + e.getOriginalMessage(),
                    false, e);
        }
    }

    /** Models sometimes wrap JSON in a code fence or a sentence, so keep only the outer object. */
    private static String onlyJson(Prompt prompt, String reply) {
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end < start) {
            throw new ModelException("The reply to " + prompt.name() + " contained no JSON.", false);
        }
        return reply.substring(start, end + 1);
    }
}
