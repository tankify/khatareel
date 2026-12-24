package com.kathareel.modelgateway.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.function.Function;

/** Asks a text model for JSON and turns the answer into a Java record. */
public final class JsonModel {

    private static final System.Logger LOG = System.getLogger(JsonModel.class.getName());

    private final ObjectMapper json = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private final TextModel model;

    public JsonModel(TextModel model) {
        this.model = model;
    }

    public <T> T ask(Prompt prompt, Class<T> replyType) {
        String reply = model.complete(prompt);
        try {
            return read(reply, replyType);
        } catch (IllegalArgumentException e) {
            throw new ModelException("The reply to " + prompt.name() + " cannot be used: " + e.getMessage(), false, e);
        }
    }

    /**
     * Asks, then converts the reply with our own rules. If the reply breaks a rule, the model is told
     * which one and gets one more try.
     *
     * @param convert turns the reply into the result, or throws IllegalArgumentException naming the broken rule
     */
    public <R, T> T askWithRules(Prompt prompt, Class<R> replyType, Function<R, T> convert) {
        try {
            return convert.apply(read(model.complete(prompt), replyType));
        } catch (IllegalArgumentException firstProblem) {
            LOG.log(System.Logger.Level.WARNING, "Asking {0} again: {1}", prompt.name(), firstProblem.getMessage());
            Prompt secondTry = prompt.withCorrection(firstProblem.getMessage());
            try {
                return convert.apply(read(model.complete(secondTry), replyType));
            } catch (IllegalArgumentException secondProblem) {
                throw new ModelException("The model broke a rule twice in " + prompt.name() + ": "
                        + secondProblem.getMessage(), false, secondProblem);
            }
        }
    }

    private <T> T read(String reply, Class<T> replyType) {
        try {
            return json.readValue(onlyJson(reply), replyType);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("The JSON does not have the expected shape. " + e.getOriginalMessage(), e);
        }
    }

    /** Models sometimes wrap JSON in a code fence or a sentence, so keep only the outer object. */
    private static String onlyJson(String reply) {
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end < start) {
            throw new IllegalArgumentException("The reply contains no JSON.");
        }
        return reply.substring(start, end + 1);
    }
}
