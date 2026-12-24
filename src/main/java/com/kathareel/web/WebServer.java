package com.kathareel.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kathareel.config.Trace;
import com.kathareel.guard.GuardrailException;
import com.kathareel.guard.RateLimitException;
import com.kathareel.modelgateway.application.ModelException;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A small web server built on the JDK, for running KathaReel on one computer.
 * It listens on localhost only, so other machines cannot reach it.
 * Every call to the API passes the {@link Gate}: sign-in, role, rate limit, guardrails, and whether
 * the things a request names belong to the person who asks.
 */
public final class WebServer {

    private static final System.Logger LOG = System.getLogger(WebServer.class.getName());
    private static final String SESSION_COOKIE = "kathareel_session";
    private static final int MAX_BODY_BYTES = 64 * 1024;
    /** Answering calls that are already running before the server stops. */
    private static final int STOP_DELAY_SECONDS = 1;
    /** Websites that point their own name at this computer must not reach the app. */
    private static final List<String> OWN_HOSTS = List.of("localhost", "127.0.0.1", "[::1]");
    private static final String CONTENT_POLICY = "default-src 'self'; img-src 'self' data:; object-src 'none'; "
            + "base-uri 'none'; frame-ancestors 'none'; form-action 'self'";

    private final ObjectMapper json = new ObjectMapper();
    private final HttpServer server;
    private final Gate gate;

    public WebServer(int port, Gate gate) throws IOException {
        this.gate = gate;
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(STOP_DELAY_SECONDS);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    /** Serves one file from resources/web. Pages hold no data, so they need no sign-in. */
    public void page(String path, String fileName, String contentType) {
        route(path, "GET", exchange -> {
            exchange.getResponseHeaders().set("Cache-Control", "no-cache");
            send(exchange, 200, contentType, readFile(fileName));
        });
    }

    /** Answers anyone, signed in or not. */
    public void openGet(String path, Supplier<Reply> action) {
        route(path, "GET", exchange -> {
            Reply reply = action.get();
            sendJson(exchange, reply.status(), reply.body());
        });
    }

    public void get(String path, Supplier<Object> action) {
        getAs(path, Role.VIEWER, visitor -> action.get());
    }

    public void getAs(String path, Role needed, Function<Visitor, Object> action) {
        route(path, "GET", exchange -> {
            Visitor visitor = admit(exchange, needed, false);
            sendJson(exchange, 200, Trace.span("GET " + path, () -> action.apply(visitor)));
        });
    }

    /** Answers "path?parameter=some-id". */
    public void getById(String path, String parameter, Function<UUID, Object> action) {
        getByText(path, Role.VIEWER, parameter, id -> action.apply(UUID.fromString(id)));
    }

    /** Answers "path?parameter=value". */
    public void getByText(String path, Role needed, String parameter, Function<String, Object> action) {
        route(path, "GET", exchange -> {
            Visitor visitor = admit(exchange, needed, false);
            String value = readParameter(exchange, parameter);
            requireOwn(visitor, parameter, value);
            sendJson(exchange, 200, Trace.span("GET " + path, () -> action.apply(value)));
        });
    }

    public void getText(String path, Role needed, Supplier<String> action) {
        route(path, "GET", exchange -> {
            admit(exchange, needed, false);
            send(exchange, 200, "text/plain", action.get().getBytes(StandardCharsets.UTF_8));
        });
    }

    /** Answers "path?name=value" with a file. */
    public void getFile(String path, String contentType, Function<String, Path> locate) {
        route(path, "GET", exchange -> {
            Visitor visitor = admit(exchange, Role.VIEWER, false);
            String name = readParameter(exchange, "name");
            if (!gate.ownsFile(visitor, name)) {
                throw notFound();
            }
            FileSender.send(exchange, locate.apply(name), contentType);
        });
    }

    public <T> void post(String path, Class<T> requestType, Function<T, Object> action) {
        postAs(path, Role.CREATOR, requestType, (visitor, request) -> action.apply(request));
    }

    public <T> void postAs(String path, Role needed, Class<T> requestType, BiFunction<Visitor, T, Object> action) {
        route(path, "POST", exchange -> {
            Visitor visitor = admit(exchange, needed, true);
            JsonNode body = readJson(exchange);
            requireOwn(visitor, body);
            T request = json.treeToValue(body, requestType);
            sendJson(exchange, 200, Trace.span("POST " + path, () -> {
                textsIn(body).forEach(text -> gate.requireAllowed(visitor, text));
                return action.apply(visitor, request);
            }));
        });
    }

    /** For passwords: like {@link #postAs}, but the text is a secret, so guardrails do not read it. */
    public <T> void postSecret(String path, Role needed, Class<T> requestType,
                               BiFunction<Visitor, T, Object> action) {
        route(path, "POST", exchange -> {
            Visitor visitor = admit(exchange, needed, true);
            sendJson(exchange, 200, action.apply(visitor, json.treeToValue(readJson(exchange), requestType)));
        });
    }

    /** Signing in and out: works without a session and can start or end one. */
    public <T> void postSession(String path, Class<T> requestType, BiFunction<Session, T, Object> action) {
        route(path, "POST", exchange -> {
            T request = json.treeToValue(readJson(exchange), requestType);
            sendJson(exchange, 200, action.apply(new Session(exchange), request));
        });
    }

    private Visitor admit(HttpExchange exchange, Role needed, boolean changesSomething) {
        Visitor visitor = gate.visitor(new Session(exchange).token())
                .orElseThrow(() -> new WebException(401, "Sign in first."));
        gate.requireCalm(visitor, changesSomething);
        if (!visitor.role().covers(needed)) {
            throw new WebException(403, "This needs the role " + needed + ". You are signed in as "
                    + visitor.name() + ", " + visitor.role() + ".");
        }
        return visitor;
    }

    /** Checks every field whose name ends with "Id", however deep it is in the request. */
    private void requireOwn(Visitor visitor, JsonNode body) {
        body.fields().forEachRemaining(field -> {
            if (field.getValue().isTextual()) {
                requireOwn(visitor, field.getKey(), field.getValue().asText());
            }
        });
        body.forEach(child -> requireOwn(visitor, child));
    }

    private void requireOwn(Visitor visitor, String field, String value) {
        if (field.endsWith("Id") && !gate.owns(visitor, field, value)) {
            throw notFound();
        }
    }

    /** The same answer for things that do not exist and things of other people, so that nobody can probe for them. */
    private static WebException notFound() {
        return new WebException(404, "This was not found among your stories.");
    }

    private void route(String path, String method, Handler handler) {
        server.createContext(path, exchange -> {
            String traceId = Trace.start();
            addSafetyHeaders(exchange.getResponseHeaders(), traceId);
            try (exchange) {
                if (!isOwnHost(exchange)) {
                    sendJson(exchange, 421, new Problem("Open this app at localhost.", traceId));
                } else if (!exchange.getRequestURI().getPath().equals(path)) {
                    sendJson(exchange, 404, new Problem("Page not found.", traceId));
                } else if (!exchange.getRequestMethod().equals(method)) {
                    sendJson(exchange, 405, new Problem("Use " + method + " here.", traceId));
                } else {
                    handleSafely(exchange, handler, traceId);
                }
            }
        });
    }

    private void handleSafely(HttpExchange exchange, Handler handler, String traceId) throws IOException {
        try {
            handler.handle(exchange);
        } catch (JsonProcessingException e) {
            sendJson(exchange, 400, new Problem("The request is not valid JSON.", traceId));
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, new Problem(e.getMessage(), traceId));
        } catch (WebException e) {
            sendJson(exchange, e.status(), new Problem(e.getMessage(), traceId));
        } catch (GuardrailException e) {
            LOG.log(System.Logger.Level.WARNING, "Guardrail stopped a request: {0}", e.topic());
            sendJson(exchange, 422, new Problem(e.getMessage(), traceId));
        } catch (RateLimitException e) {
            exchange.getResponseHeaders().set("Retry-After", String.valueOf(e.retryAfterSeconds()));
            sendJson(exchange, 429, new Problem(e.getMessage(), traceId));
        } catch (ModelException e) {
            LOG.log(System.Logger.Level.WARNING, "Model call failed: {0}", e.getMessage());
            sendJson(exchange, 502, new Problem(e.getMessage(), traceId));
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.ERROR, "Request failed", e);
            sendJson(exchange, 500, new Problem(e.getMessage(), traceId));
        }
    }

    private static void addSafetyHeaders(Headers headers, String traceId) {
        headers.set("X-Trace-Id", traceId);
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("Referrer-Policy", "no-referrer");
        headers.set("Content-Security-Policy", CONTENT_POLICY);
        headers.set("Cache-Control", "no-store");
    }

    private static boolean isOwnHost(HttpExchange exchange) {
        String host = exchange.getRequestHeaders().getFirst("Host");
        return host != null && OWN_HOSTS.contains(host.replaceFirst(":\\d+$", ""));
    }

    private static String readParameter(HttpExchange exchange, String parameter) {
        String query = exchange.getRequestURI().getQuery();
        String prefix = parameter + "=";
        if (query == null || !query.startsWith(prefix)) {
            throw new IllegalArgumentException("The address needs ?" + prefix + "...");
        }
        return query.substring(prefix.length());
    }

    /** Browsers let any website post plain forms to localhost, but not JSON. This keeps other sites out. */
    private JsonNode readJson(HttpExchange exchange) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.startsWith("application/json")) {
            throw new IllegalArgumentException("Send the request as application/json.");
        }
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            throw new WebException(413, "The request is too big.");
        }
        JsonNode request = json.readTree(body);
        if (!request.isObject()) {
            throw new IllegalArgumentException("The request must be a JSON object.");
        }
        return request;
    }

    private static List<String> textsIn(JsonNode node) {
        if (node.isTextual()) {
            return List.of(node.asText());
        }
        List<String> texts = new ArrayList<>();
        node.forEach(child -> texts.addAll(textsIn(child)));
        return texts;
    }

    private void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        send(exchange, status, "application/json", json.writeValueAsBytes(body));
    }

    private static void send(HttpExchange exchange, int status, String contentType, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=utf-8");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }

    private static byte[] readFile(String fileName) throws IOException {
        try (InputStream file = WebServer.class.getResourceAsStream("/web/" + fileName)) {
            if (file == null) {
                throw new IllegalStateException("Missing file resources/web/" + fileName);
            }
            return file.readAllBytes();
        }
    }

    /** An answer with its own HTTP status. */
    public record Reply(int status, Object body) {
    }

    record Problem(String message, String traceId) {
    }

    private interface Handler {
        void handle(HttpExchange exchange) throws IOException;
    }

    /** The cookie that keeps a person signed in. Scripts cannot read it, and other websites cannot send it. */
    public static final class Session {

        private static final String RULES = "; Path=/; HttpOnly; SameSite=Strict";

        private final HttpExchange exchange;

        private Session(HttpExchange exchange) {
            this.exchange = exchange;
        }

        /** The token in the cookie, or empty. */
        public String token() {
            String cookies = exchange.getRequestHeaders().getFirst("Cookie");
            return Arrays.stream((cookies == null ? "" : cookies).split(";"))
                    .map(String::strip)
                    .filter(cookie -> cookie.startsWith(SESSION_COOKIE + "="))
                    .map(cookie -> cookie.substring(SESSION_COOKIE.length() + 1))
                    .findFirst()
                    .orElse("");
        }

        /** The browser forgets the cookie when it closes; the server can end the session earlier. */
        public void start(String token) {
            exchange.getResponseHeaders().set("Set-Cookie", SESSION_COOKIE + "=" + token + RULES);
        }

        public void end() {
            exchange.getResponseHeaders().set("Set-Cookie", SESSION_COOKIE + "=" + RULES + "; Max-Age=0");
        }
    }
}
