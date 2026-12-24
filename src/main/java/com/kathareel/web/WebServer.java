package com.kathareel.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kathareel.config.Trace;
import com.kathareel.modelgateway.application.ModelException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A small web server built on the JDK, for running KathaReel on one computer.
 * It listens on localhost only, so other machines cannot reach it.
 */
public final class WebServer {

    private static final System.Logger LOG = System.getLogger(WebServer.class.getName());

    private final ObjectMapper json = new ObjectMapper();
    private final HttpServer server;

    public WebServer(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    /** Serves one file from resources/web. */
    public void page(String path, String fileName, String contentType) {
        route(path, "GET", exchange -> send(exchange, 200, contentType, readFile(fileName)));
    }

    public void get(String path, Supplier<Object> action) {
        route(path, "GET", exchange -> sendJson(exchange, 200, action.get()));
    }

    /** Answers "path?parameter=some-id". */
    public void getById(String path, String parameter, Function<UUID, Object> action) {
        route(path, "GET", exchange ->
                sendJson(exchange, 200, action.apply(readId(exchange.getRequestURI().getQuery(), parameter))));
    }

    public <T> void post(String path, Class<T> requestType, Function<T, Object> action) {
        route(path, "POST", exchange -> {
            requireJson(exchange);
            T request = json.readValue(exchange.getRequestBody(), requestType);
            sendJson(exchange, 200, action.apply(request));
        });
    }

    private static UUID readId(String query, String parameter) {
        String prefix = parameter + "=";
        if (query == null || !query.startsWith(prefix)) {
            throw new IllegalArgumentException("The address needs ?" + prefix + "...");
        }
        return UUID.fromString(query.substring(prefix.length()));
    }

    private void route(String path, String method, HttpHandler handler) {
        server.createContext(path, exchange -> {
            String traceId = Trace.start();
            try (exchange) {
                if (!exchange.getRequestURI().getPath().equals(path)) {
                    sendJson(exchange, 404, new Problem("Page not found.", traceId));
                } else if (!exchange.getRequestMethod().equals(method)) {
                    sendJson(exchange, 405, new Problem("Use " + method + " here.", traceId));
                } else {
                    handleSafely(exchange, handler, traceId);
                }
            }
        });
    }

    private void handleSafely(HttpExchange exchange, HttpHandler handler, String traceId) throws IOException {
        try {
            handler.handle(exchange);
        } catch (JsonProcessingException e) {
            sendJson(exchange, 400, new Problem("The request is not valid JSON.", traceId));
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, new Problem(e.getMessage(), traceId));
        } catch (ModelException e) {
            LOG.log(System.Logger.Level.WARNING, "Model call failed: {0}", e.getMessage());
            sendJson(exchange, 502, new Problem(e.getMessage(), traceId));
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.ERROR, "Request failed", e);
            sendJson(exchange, 500, new Problem(e.getMessage(), traceId));
        }
    }

    /** Browsers let any website post plain forms to localhost, but not JSON. This keeps other sites out. */
    private static void requireJson(HttpExchange exchange) {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.startsWith("application/json")) {
            throw new IllegalArgumentException("Send the request as application/json.");
        }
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

    record Problem(String message, String traceId) {
    }
}
