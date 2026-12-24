package com.kathareel.picture.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Retry;
import com.kathareel.picture.application.ImagePrompt;
import com.kathareel.picture.application.ImagePrompt.Shape;
import com.sun.net.httpserver.HttpServer;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.List;
import java.util.Queue;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Talks to a small local server that answers like Cloudflare, so no account is needed. */
class CloudflareImageModelTest {

    private static final String DAILY_LIMIT =
            "{\"success\": false, \"errors\": [{\"code\": 3036, \"message\": \"used up\"}]}";
    private static final String BUSY =
            "{\"success\": false, \"errors\": [{\"code\": 3040, \"message\": \"Capacity exceeded\"}]}";
    private static final String WRONG_TOKEN =
            "{\"success\": false, \"errors\": [{\"code\": 10000, \"message\": \"Authentication error\"}]}";

    @Test
    void sendsPromptSizeAndSmallReferencesAndReturnsPng() throws IOException {
        Path reference = Files.write(Files.createTempFile("asset", ".png"), picture("png", 1024, 576));
        try (FakeCloudflare server = new FakeCloudflare().answers(200, jpegReply())) {
            byte[] png = model(server).draw(
                    new ImagePrompt("नमस्ते, a boy", List.of(reference, reference), Shape.WIDE, 42));

            assertEquals("PNG", new String(png, 1, 3, StandardCharsets.US_ASCII));
            assertEquals("/client/v4/accounts/account-1/ai/run/@cf/black-forest-labs/flux-2-klein-4b", server.path);
            assertEquals("Bearer secret-token", server.authorization);
            String form = new String(server.body, StandardCharsets.UTF_8);
            assertTrue(form.contains("name=\"prompt\"") && form.contains("नमस्ते, a boy"));
            assertTrue(form.contains("name=\"input_image_0\"") && form.contains("name=\"input_image_1\""));
            assertEquals(496, ImageIO.read(new ByteArrayInputStream(Images.shrink(reference, 496))).getWidth());
        }
    }

    @Test
    void triesAgainWhenBusy() throws IOException {
        try (FakeCloudflare server = new FakeCloudflare().answers(429, BUSY).answers(200, jpegReply())) {
            model(server).draw(new ImagePrompt("A boy", List.of(), Shape.SQUARE, 1));

            assertEquals(2, server.calls);
        }
    }

    @Test
    void stopsAtTheDailyLimit() throws IOException {
        try (FakeCloudflare server = new FakeCloudflare().answers(429, DAILY_LIMIT)) {
            ModelException e = assertThrows(ModelException.class,
                    () -> model(server).draw(new ImagePrompt("A boy", List.of(), Shape.SQUARE, 1)));

            assertEquals(1, server.calls);
            assertTrue(e.getMessage().contains("used up"));
        }
    }

    @Test
    void explainsAWrongTokenWithoutShowingIt() throws IOException {
        try (FakeCloudflare server = new FakeCloudflare().answers(401, WRONG_TOKEN)) {
            ModelException e = assertThrows(ModelException.class,
                    () -> model(server).draw(new ImagePrompt("A boy", List.of(), Shape.SQUARE, 1)));

            assertTrue(e.getMessage().contains("CLOUDFLARE_API_TOKEN"));
            assertFalse(e.getMessage().contains("secret-token"));
        }
    }

    private static CloudflareImageModel model(FakeCloudflare server) {
        return new CloudflareImageModel(server.uri(), "account-1", "secret-token", new Retry(3, Duration.ofMillis(1)));
    }

    private static String jpegReply() throws IOException {
        String image = Base64.getEncoder().encodeToString(picture("jpg", 64, 64));
        return "{\"success\": true, \"errors\": [], \"result\": {\"image\": \"" + image + "\"}}";
    }

    private static byte[] picture(String format, int width, int height) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, bytes);
        return bytes.toByteArray();
    }

    private static final class FakeCloudflare implements AutoCloseable {

        volatile int calls;
        volatile String path;
        volatile String authorization;
        volatile byte[] body;
        private final Queue<Answer> answers = new ArrayDeque<>();
        private final HttpServer server;

        FakeCloudflare() throws IOException {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                calls = calls + 1;
                path = exchange.getRequestURI().getPath();
                authorization = exchange.getRequestHeaders().getFirst("Authorization");
                body = exchange.getRequestBody().readAllBytes();
                Answer answer = answers.remove();
                byte[] bytes = answer.body().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(answer.status(), bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
        }

        FakeCloudflare answers(int status, String reply) {
            answers.add(new Answer(status, reply));
            return this;
        }

        URI uri() {
            return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        }

        @Override
        public void close() {
            server.stop(0);
        }

        record Answer(int status, String body) {
        }
    }
}
