package com.kathareel.modelgateway.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.Retry;
import com.kathareel.modelgateway.application.TextModel;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Checks the real provider clients against a small local server, so no key or internet is needed. */
class ProviderTest {

    private static final Prompt PROMPT = new Prompt("test", "Be brief", "Hello");
    private static final String CLAUDE_REPLY = """
            {"stop_reason": "end_turn", "content": [
              {"type": "thinking", "thinking": "hidden"}, {"type": "text", "text": "Namaste"}]}""";
    private static final String GEMINI_REPLY = """
            {"candidates": [{"finishReason": "STOP", "content": {"parts": [
              {"text": "hidden", "thought": true}, {"text": "Namaste"}]}}]}""";

    @Test
    void claudeSendsTheKeyAndReturnsOnlyTheAnswer() throws IOException {
        try (FakeServer server = new FakeServer(200, CLAUDE_REPLY)) {
            assertEquals("Namaste", new AnthropicTextModel(server.uri(), "key-1", "some-model").complete(PROMPT));

            assertEquals("/v1/messages", server.path);
            assertEquals("key-1", server.header("x-api-key"));
            assertEquals("2026-10-21", server.header("anthropic-version"));
            assertTrue(server.body.contains("\"system\":\"Be brief\""));
        }
    }

    @Test
    void geminiSendsTheKeyAndReturnsOnlyTheAnswer() throws IOException {
        try (FakeServer server = new FakeServer(200, GEMINI_REPLY)) {
            assertEquals("Namaste", new GeminiTextModel(server.uri(), "key-2", "some-model").complete(PROMPT));

            assertEquals("/v1beta/models/some-model:generateContent", server.path);
            assertEquals("key-2", server.header("x-goog-api-key"));
        }
    }

    @Test
    void retriesABusyServer() throws IOException {
        try (FakeServer server = new FakeServer(200, CLAUDE_REPLY)) {
            server.failuresBeforeSuccess = 2;
            TextModel claude = new AnthropicTextModel(server.uri(), "key", "some-model");
            Retry retry = new Retry(3, Duration.ofMillis(1));

            assertEquals("Namaste", retry.call("test", () -> claude.complete(PROMPT)));
            assertEquals(3, server.calls.get());
        }
    }

    @Test
    void doesNotRetryAWrongKeyAndNeverShowsIt() throws IOException {
        String error = "{\"error\": {\"message\": \"invalid x-api-key\"}}";
        try (FakeServer server = new FakeServer(401, error)) {
            TextModel claude = new AnthropicTextModel(server.uri(), "my-secret", "some-model");
            Retry retry = new Retry(3, Duration.ofMillis(1));

            ModelException e = assertThrows(ModelException.class, () -> retry.call("test", () -> claude.complete(PROMPT)));

            assertEquals(1, server.calls.get());
            assertTrue(e.getMessage().contains("401"));
            assertFalse(e.getMessage().contains("my-secret"));
        }
    }

    private static final class FakeServer implements AutoCloseable {

        final AtomicInteger calls = new AtomicInteger();
        volatile int failuresBeforeSuccess;
        volatile String path;
        volatile String body;
        private volatile HttpExchange lastExchange;
        private final HttpServer server;

        FakeServer(int status, String reply) throws IOException {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                lastExchange = exchange;
                path = exchange.getRequestURI().getPath();
                body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                boolean busy = calls.incrementAndGet() <= failuresBeforeSuccess;
                byte[] bytes = (busy ? "{}" : reply).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(busy ? 529 : status, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
        }

        URI uri() {
            return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        }

        String header(String name) {
            return lastExchange.getRequestHeaders().getFirst(name);
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
