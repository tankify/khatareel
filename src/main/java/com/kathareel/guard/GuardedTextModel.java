package com.kathareel.guard;

import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.TextModel;

/** Decorator: checks what goes into a text model and what comes out. */
public final class GuardedTextModel implements TextModel {

    private final TextModel model;

    public GuardedTextModel(TextModel model) {
        this.model = model;
    }

    @Override
    public String complete(Prompt prompt) {
        ContentRules.checkInput(prompt.input());
        String reply = model.complete(prompt);
        ContentRules.checkOutput(reply);
        return reply;
    }
}
