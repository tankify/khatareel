package com.kathareel.picture.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Retry;
import com.kathareel.picture.application.ImageModel;
import com.kathareel.picture.application.ImagePrompt;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;

/**
 * Draws with FLUX.2 klein on Cloudflare Workers AI, which is free up to a daily limit.
 * See https://developers.cloudflare.com/workers-ai/models/flux-2-klein-4b/
 */
final class CloudflareImageModel implements ImageModel {

    static final URI DEFAULT_BASE = URI.create("https://api.cloudflare.com");

    private static final System.Logger LOG = System.getLogger(CloudflareImageModel.class.getName());
    private static final String MODEL = "@cf/black-forest-labs/flux-2-klein-4b";
    private static final int MAX_REFERENCES = 4;
    /** Cloudflare accepts references smaller than 512 x 512. */
    private static final int MAX_REFERENCE_SIDE = 496;
    private static final int DAILY_LIMIT_USED = 3036;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REPLY_TIMEOUT = Duration.ofMinutes(2);

    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    private final URI address;
    private final String apiToken;
    private final Retry retry;

    CloudflareImageModel(URI base, String accountId, String apiToken, Retry retry) {
        this.address = base.resolve("/client/v4/accounts/" + accountId + "/ai/run/" + MODEL);
        this.apiToken = apiToken;
        this.retry = retry;
    }

    @Override
    public byte[] draw(ImagePrompt prompt) {
        MultipartForm form = formFor(prompt);
        byte[] body = form.finish();
        return retry.call("a picture", () -> send(form.contentType(), body, prompt.references().size()));
    }

    private static MultipartForm formFor(ImagePrompt prompt) {
        if (prompt.references().size() > MAX_REFERENCES) {
            throw new IllegalArgumentException("Cloudflare accepts at most " + MAX_REFERENCES + " references.");
        }
        MultipartForm form = new MultipartForm()
                .text("prompt", prompt.text())
                .text("width", String.valueOf(prompt.shape().width()))
                .text("height", String.valueOf(prompt.shape().height()))
                .text("seed", String.valueOf(prompt.seed()));
        try {
            for (int i = 0; i < prompt.references().size(); i++) {
                form.png("input_image_" + i, Images.shrink(prompt.references().get(i), MAX_REFERENCE_SIDE));
            }
        } catch (IOException e) {
            throw new ModelException("A reference picture could not be read: " + e.getMessage(), false, e);
        }
        return form;
    }

    private byte[] send(String contentType, byte[] body, int references) {
        HttpRequest request = HttpRequest.newBuilder(address)
                .timeout(REPLY_TIMEOUT)
                .header("Authorization", "Bearer " + apiToken)
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        try {
            long started = System.nanoTime();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            byte[] png = pictureIn(response);
            LOG.log(System.Logger.Level.INFO, "Cloudflare drew a picture with {0} references in {1} seconds",
                    references, Duration.ofNanos(System.nanoTime() - started).toSeconds());
            return png;
        } catch (IOException e) {
            throw new ModelException("Cloudflare could not be reached: " + e.getMessage(), true, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ModelException("Stopped while waiting for Cloudflare", false, e);
        }
    }

    private byte[] pictureIn(HttpResponse<String> response) {
        JsonNode reply = parse(response.body());
        String image = reply.path("result").path("image").asText("");
        if (response.statusCode() != 200 || image.isEmpty()) {
            throw failure(response.statusCode(), reply.path("errors").path(0));
        }
        try {
            return Images.toPng(Base64.getDecoder().decode(image));
        } catch (IOException | IllegalArgumentException e) {
            throw new ModelException("Cloudflare sent a picture that cannot be read: " + e.getMessage(), false, e);
        }
    }

    private JsonNode parse(String body) {
        try {
            return json.readTree(body);
        } catch (IOException e) {
            return json.createObjectNode(); // an error page instead of JSON; the status says what went wrong
        }
    }

    private static ModelException failure(int status, JsonNode error) {
        if (error.path("code").asInt() == DAILY_LIMIT_USED) {
            return new ModelException("Today's free Cloudflare pictures are used up. They come back at 5:30 AM India "
                    + "time. Finished pictures are saved. To go on now, set KATHAREEL_IMAGE_PROVIDER=local.", false);
        }
        String hint = status == 401 || status == 403
                ? " Check CLOUDFLARE_ACCOUNT_ID and CLOUDFLARE_API_TOKEN in .env." : "";
        return new ModelException("Cloudflare answered " + status + ": "
                + error.path("message").asText("no details given") + hint, status == 429 || status >= 500);
    }
}
