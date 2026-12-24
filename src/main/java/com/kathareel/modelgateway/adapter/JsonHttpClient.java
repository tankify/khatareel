package com.kathareel.modelgateway.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kathareel.modelgateway.application.ModelException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

/** Posts JSON and turns every kind of failure into a {@link ModelException}. Never logs headers: they hold keys. */
final class JsonHttpClient {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Set<Integer> RETRYABLE_CLIENT_ERRORS = Set.of(408, 409, 429);

    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    private final Duration replyTimeout;

    JsonHttpClient(Duration replyTimeout) {
        this.replyTimeout = replyTimeout;
    }

    JsonNode post(URI uri, Map<String, String> headers, Object body) {
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                    .timeout(replyTimeout)
                    .header("content-type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
            headers.forEach(request::header);

            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw failure(uri, response);
            }
            return json.readTree(response.body());
        } catch (IOException e) {
            throw new ModelException("Could not reach " + uri.getHost() + ": " + e, true, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ModelException("Stopped while waiting for " + uri.getHost(), false, e);
        }
    }

    private ModelException failure(URI uri, HttpResponse<String> response) {
        int status = response.statusCode();
        boolean retryable = status >= 500 || RETRYABLE_CLIENT_ERRORS.contains(status);
        return new ModelException(
                uri.getHost() + " answered " + status + ": " + errorMessage(response.body()), retryable);
    }

    /** Anthropic and Gemini both put the explanation at error.message. */
    private String errorMessage(String body) {
        try {
            return json.readTree(body).path("error").path("message").asText("no details given");
        } catch (IOException e) {
            return "no details given";
        }
    }
}
