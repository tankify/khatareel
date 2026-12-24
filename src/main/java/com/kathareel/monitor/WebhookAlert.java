package com.kathareel.monitor;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Sends the alert as plain text to an address the owner chose, such as a private topic at ntfy.sh for a phone. */
final class WebhookAlert implements AlertChannel {

    private static final Duration TIME_LIMIT = Duration.ofSeconds(10);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIME_LIMIT).build();
    private final URI address;

    WebhookAlert(URI address) {
        this.address = address;
    }

    @Override
    public void send(Alert alert) {
        HttpRequest request = HttpRequest.newBuilder(address)
                .timeout(TIME_LIMIT)
                .header("Content-Type", "text/plain; charset=utf-8")
                .header("X-Title", "KathaReel")
                .header("X-Priority", "high")
                .POST(HttpRequest.BodyPublishers.ofString(
                        alert.subject() + "\n" + alert.message() + "\nTrace: " + alert.traceId()))
                .build();
        try {
            int status = http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status >= 300) {
                throw new IllegalStateException("The alert address answered " + status);
            }
        } catch (IOException e) {
            throw new IllegalStateException("The alert address could not be reached", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
