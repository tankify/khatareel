package com.kathareel.modelgateway.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.modelgateway.adapter.FallbackTextModel.NamedModel;
import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.TextModel;
import java.util.List;
import org.junit.jupiter.api.Test;

class FallbackTextModelTest {

    private static final Prompt PROMPT = new Prompt("test", "instructions", "input");
    private static final TextModel BUSY = failing("busy", true);
    private static final TextModel WRONG_KEY = failing("wrong key", false);
    private static final TextModel WORKING = prompt -> "answer";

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

    private static FallbackTextModel models(TextModel... models) {
        return new FallbackTextModel(List.of(models).stream().map(model -> new NamedModel("name", model)).toList());
    }

    private static TextModel failing(String message, boolean retryable) {
        return prompt -> {
            throw new ModelException(message, retryable);
        };
    }
}
