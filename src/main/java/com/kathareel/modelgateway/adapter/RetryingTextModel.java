package com.kathareel.modelgateway.adapter;

import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.TextModel;
import java.time.Duration;

/** Decorator: adds retries with growing waits to any model. */
final class RetryingTextModel implements TextModel {

    private static final System.Logger LOG = System.getLogger(RetryingTextModel.class.getName());

    private final TextModel model;
    private final int maxAttempts;
    private final Duration firstWait;

    RetryingTextModel(TextModel model, int maxAttempts, Duration firstWait) {
        this.model = model;
        this.maxAttempts = maxAttempts;
        this.firstWait = firstWait;
    }

    @Override
    public String complete(Prompt prompt) {
        Duration wait = firstWait;
        for (int attempt = 1; ; attempt++) {
            try {
                return model.complete(prompt);
            } catch (ModelException e) {
                if (!e.retryable() || attempt >= maxAttempts) {
                    throw e;
                }
                LOG.log(System.Logger.Level.WARNING, "Attempt {0} of {1} for {2} failed, waiting {3} ms: {4}",
                        attempt, maxAttempts, prompt.name(), wait.toMillis(), e.getMessage());
                pause(wait);
                wait = wait.multipliedBy(2);
            }
        }
    }

    private static void pause(Duration wait) {
        try {
            Thread.sleep(wait);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ModelException("Stopped while waiting to retry", false, e);
        }
    }
}
