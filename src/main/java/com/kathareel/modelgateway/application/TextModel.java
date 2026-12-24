package com.kathareel.modelgateway.application;

/** Any model that answers text with text. Agents depend on this, never on a provider. */
public interface TextModel {

    /** @throws ModelException if the model cannot answer */
    String complete(Prompt prompt);
}
