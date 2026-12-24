package com.kathareel.picture.adapter;

import com.kathareel.config.Settings;
import com.kathareel.modelgateway.application.CircuitBreakers;
import com.kathareel.modelgateway.application.ProtectedCall;
import com.kathareel.modelgateway.application.Retry;
import com.kathareel.picture.application.ImageModel;
import java.time.Duration;

/** Builds the image model chosen in the settings. */
public final class ImageModelFactory {

    private static final String SAMPLE = "sample";
    private static final int MAX_ATTEMPTS = 3;
    private static final Duration FIRST_WAIT = Duration.ofSeconds(3);

    private ImageModelFactory() {
    }

    public static ImageModel create(Settings settings, CircuitBreakers breakers) {
        String provider = providerIn(settings);
        return switch (provider) {
            case SAMPLE -> new SampleImageModel();
            case "local" -> protect("Pictures on this Mac", new LocalImageModel(settings.commandFolders()), breakers);
            case "cloudflare" -> protect("Cloudflare pictures", new CloudflareImageModel(
                    CloudflareImageModel.DEFAULT_BASE,
                    settings.require("CLOUDFLARE_ACCOUNT_ID"),
                    settings.require("CLOUDFLARE_API_TOKEN"),
                    new Retry(MAX_ATTEMPTS, FIRST_WAIT)), breakers);
            default -> throw new IllegalArgumentException(
                    "KATHAREEL_IMAGE_PROVIDER must be sample, local or cloudflare, but was " + provider + ".");
        };
    }

    /** The Cloudflare model already retries, so nothing is tried again here. */
    private static ImageModel protect(String name, ImageModel model, CircuitBreakers breakers) {
        ProtectedCall call = ProtectedCall.around(name, breakers, Retry.never());
        return prompt -> call.run(() -> model.draw(prompt));
    }

    public static String providerIn(Settings settings) {
        return settings.find("KATHAREEL_IMAGE_PROVIDER").orElse(SAMPLE);
    }
}
