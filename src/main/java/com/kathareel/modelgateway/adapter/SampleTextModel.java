package com.kathareel.modelgateway.adapter;

import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.TextModel;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Returns canned replies from resources/samples, so the project runs without a key or a network. */
final class SampleTextModel implements TextModel {

    @Override
    public String complete(Prompt prompt) {
        String path = "/samples/" + prompt.name() + ".json";
        try (InputStream file = SampleTextModel.class.getResourceAsStream(path)) {
            if (file == null) {
                throw new IllegalStateException("No sample reply at " + path);
            }
            return new String(file.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + path, e);
        }
    }
}
