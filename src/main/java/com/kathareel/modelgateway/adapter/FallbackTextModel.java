package com.kathareel.modelgateway.adapter;

import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.TextModel;
import java.util.List;

/** Decorator: when a model is busy or out of quota, asks the next one in the list. */
final class FallbackTextModel implements TextModel {

    private static final System.Logger LOG = System.getLogger(FallbackTextModel.class.getName());

    private final List<NamedModel> models;

    FallbackTextModel(List<NamedModel> models) {
        if (models.isEmpty()) {
            throw new IllegalArgumentException("At least one model is needed.");
        }
        this.models = List.copyOf(models);
    }

    @Override
    public String complete(Prompt prompt) {
        ModelException lastFailure = null;
        for (NamedModel candidate : models) {
            try {
                LOG.log(System.Logger.Level.INFO, "Asking {0} for {1}. This can take a minute or two.",
                        candidate.name(), prompt.name());
                String reply = candidate.model().complete(prompt);
                LOG.log(System.Logger.Level.INFO, "{0} answered by {1}", prompt.name(), candidate.name());
                return reply;
            } catch (ModelException e) {
                if (!e.retryable()) {
                    throw e;
                }
                LOG.log(System.Logger.Level.WARNING, "{0} is not available: {1}", candidate.name(), e.getMessage());
                lastFailure = e;
            }
        }
        throw new ModelException("Every model is busy or out of quota. Wait a minute and try again. Last answer: "
                + lastFailure.getMessage(), true, lastFailure);
    }

    record NamedModel(String name, TextModel model) {
    }
}
