package com.kathareel.modelgateway.adapter;

import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.TextModel;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Decorator: when a model is busy or out of quota, asks the next one in the list.
 * It remembers the busy one and leaves it alone for a while, so later calls do not wait for it again.
 */
final class FallbackTextModel implements TextModel {

    private static final System.Logger LOG = System.getLogger(FallbackTextModel.class.getName());

    private final List<NamedModel> models;
    private final Duration restTime;
    private final InstantSource clock;
    private final Map<String, Instant> restingUntil = new ConcurrentHashMap<>();

    FallbackTextModel(List<NamedModel> models, Duration restTime, InstantSource clock) {
        if (models.isEmpty()) {
            throw new IllegalArgumentException("At least one model is needed.");
        }
        this.models = List.copyOf(models);
        this.restTime = restTime;
        this.clock = clock;
    }

    @Override
    public String complete(Prompt prompt) {
        ModelException lastFailure = null;
        for (NamedModel candidate : modelsToAsk()) {
            try {
                LOG.log(System.Logger.Level.INFO, "Asking {0} for {1}", candidate.name(), prompt.name());
                String reply = candidate.model().complete(prompt);
                LOG.log(System.Logger.Level.INFO, "{0} answered", candidate.name());
                return reply;
            } catch (ModelException e) {
                if (!e.retryable()) {
                    throw e;
                }
                restingUntil.put(candidate.name(), clock.instant().plus(restTime));
                LOG.log(System.Logger.Level.WARNING, "{0} is not available, leaving it alone for {1} minutes: {2}",
                        candidate.name(), restTime.toMinutes(), e.getMessage());
                lastFailure = e;
            }
        }
        throw new ModelException("Every model is busy or out of quota. Wait a minute and try again. Last answer: "
                + lastFailure.getMessage(), true, lastFailure);
    }

    /** The models that are not resting. If all of them are, it is still better to try than to give up. */
    private List<NamedModel> modelsToAsk() {
        Instant now = clock.instant();
        List<NamedModel> rested = models.stream()
                .filter(model -> !restingUntil.getOrDefault(model.name(), Instant.MIN).isAfter(now))
                .toList();
        return rested.isEmpty() ? models : rested;
    }

    record NamedModel(String name, TextModel model) {
    }
}
