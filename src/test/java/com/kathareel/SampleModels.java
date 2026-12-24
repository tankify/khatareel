package com.kathareel;

import com.kathareel.config.Settings;
import com.kathareel.modelgateway.adapter.TextModelFactory;
import com.kathareel.modelgateway.application.CircuitBreakers;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.picture.adapter.ImageModelFactory;
import com.kathareel.picture.application.ImageModel;
import java.time.InstantSource;
import java.util.Map;

/** Models with canned answers, for tests that need no network and no key. */
public final class SampleModels {

    private static final Settings SETTINGS = new Settings(Map.of("KATHAREEL_PROVIDER", "sample"));

    private SampleModels() {
    }

    public static JsonModel text() {
        return new JsonModel(TextModelFactory.create(SETTINGS, new CircuitBreakers(InstantSource.system())));
    }

    public static ImageModel image() {
        return ImageModelFactory.create(SETTINGS, new CircuitBreakers(InstantSource.system()));
    }
}
