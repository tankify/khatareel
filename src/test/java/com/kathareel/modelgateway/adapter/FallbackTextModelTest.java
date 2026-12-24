package com.kathareel.modelgateway.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.modelgateway.adapter.FallbackTextModel.Candidate;
import com.kathareel.modelgateway.application.CircuitBreakers;
import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.TextModel;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class FallbackTextModelTest {

    private static final Prompt PROMPT = new Prompt("test", "instructions", "input");
    private static final TextModel BUSY = failing("busy", true);
    private static final TextModel WRONG_KEY = failing("wrong key", false);
    private static final TextModel WORKING = prompt -> "answer";

    private Instant now = Instant.parse("2026-12-24T06:00:00Z");

    @Test
    void asksTheNextModelWhenOneIsBusy() {
        assertEquals("answer", models(BUSY, BUSY, WORKING).complete(PROMPT));
    }

    @Test
    void stopsAtOnceWhenAnotherModelCannotHelp() {
        ModelException e = assertThrows(ModelException.class, () -> models(WRONG_KEY, WORKING).complete(PROMPT));

        assertEquals("wrong key", e.getMessage());
    }

    @Test
    void saysSoWhenEveryModelIsBusy() {
        ModelException e = assertThrows(ModelException.class, () -> models(BUSY, BUSY).complete(PROMPT));

        assertTrue(e.getMessage().contains("Every model is busy"));
    }

    @Test
    void leavesABusyModelAloneForFiveMinutes() {
        AtomicInteger callsToBusy = new AtomicInteger();
        FallbackTextModel model = models(prompt -> {
            callsToBusy.incrementAndGet();
            return BUSY.complete(prompt);
        }, WORKING);

        model.complete(PROMPT);
        model.complete(PROMPT);
        assertEquals(1, callsToBusy.get());

        now = now.plus(Duration.ofMinutes(5));
        model.complete(PROMPT);
        assertEquals(2, callsToBusy.get());
    }

    @Test
    void triesRestingModelsWhenNothingElseIsLeft() {
        AtomicInteger calls = new AtomicInteger();
        FallbackTextModel model = models(prompt -> {
            if (calls.incrementAndGet() == 1) {
                throw new ModelException("busy", true);
            }
            return "answer";
        });

        assertThrows(ModelException.class, () -> model.complete(PROMPT));
        assertEquals("answer", model.complete(PROMPT));
    }

    private FallbackTextModel models(TextModel... models) {
        CircuitBreakers breakers = new CircuitBreakers(() -> now);
        List<Candidate> candidates = IntStream.range(0, models.length)
                .mapToObj(i -> new Candidate(models[i], breakers.create("model-" + i, 1, Duration.ofMinutes(5))))
                .toList();
        return new FallbackTextModel(candidates);
    }

    private static TextModel failing(String message, boolean retryable) {
        return prompt -> {
            throw new ModelException(message, retryable);
        };
    }
}
