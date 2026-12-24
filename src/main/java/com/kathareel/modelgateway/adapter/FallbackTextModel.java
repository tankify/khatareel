package com.kathareel.modelgateway.adapter;

import com.kathareel.config.Trace;
import com.kathareel.modelgateway.application.CircuitBreaker;
import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.TextModel;
import java.util.List;

/**
 * Decorator: when a model is busy or out of quota, asks the next one in the list.
 * Each model has its own circuit breaker, so later calls do not wait for a busy one again.
 */
final class FallbackTextModel implements TextModel {

    private static final System.Logger LOG = System.getLogger(FallbackTextModel.class.getName());

    private final List<Candidate> candidates;

    FallbackTextModel(List<Candidate> candidates) {
        if (candidates.isEmpty()) {
            throw new IllegalArgumentException("At least one model is needed.");
        }
        this.candidates = List.copyOf(candidates);
    }

    @Override
    public String complete(Prompt prompt) {
        ModelException lastFailure = null;
        for (Candidate candidate : candidatesToAsk()) {
            CircuitBreaker breaker = candidate.breaker();
            try {
                LOG.log(System.Logger.Level.INFO, "Asking {0} for {1}", breaker.service(), prompt.name());
                String reply = Trace.span(breaker.service(), () -> candidate.model().complete(prompt));
                breaker.succeeded();
                return reply;
            } catch (ModelException e) {
                if (!e.retryable()) {
                    throw e;
                }
                breaker.failed();
                LOG.log(System.Logger.Level.WARNING, "{0} is not available: {1}", breaker.service(), e.getMessage());
                lastFailure = e;
            }
        }
        throw new ModelException("Every model is busy or out of quota. Wait a minute and try again. Last answer: "
                + lastFailure.getMessage(), true, lastFailure);
    }

    /** The models that are not resting. If all of them are, it is still better to try than to give up. */
    private List<Candidate> candidatesToAsk() {
        List<Candidate> rested = candidates.stream().filter(candidate -> !candidate.breaker().isOpen()).toList();
        return rested.isEmpty() ? candidates : rested;
    }

    /** One model and the circuit breaker that watches it. */
    record Candidate(TextModel model, CircuitBreaker breaker) {
    }
}
