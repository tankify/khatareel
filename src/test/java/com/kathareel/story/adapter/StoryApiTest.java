package com.kathareel.story.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kathareel.config.Settings;
import com.kathareel.modelgateway.adapter.TextModelFactory;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.story.application.CreateStories;
import com.kathareel.story.application.InMemoryStoryRepository;
import com.kathareel.story.application.SelectStory;
import com.kathareel.story.application.StoryJudge;
import com.kathareel.story.application.StoryRepository;
import com.kathareel.story.application.StoryWriter;
import com.kathareel.web.WebServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Functional test: does what the web screen does, over real HTTP, on the sample model. */
class StoryApiTest {

    private static final String JSON = "application/json";

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void createsStoriesThenRemembersThePick() throws Exception {
        withServer((port, repository) -> {
            JsonNode batch = json.readTree(post(port, "create", JSON, "{\"idea\": \"A boy at the park\"}").body());
            assertEquals(3, batch.path("stories").size());

            String batchId = batch.path("id").asText();
            String storyId = batch.path("stories").path(1).path("id").asText();
            String pick = "{\"batchId\": \"" + batchId + "\", \"storyId\": \"" + storyId + "\"}";
            assertEquals(200, post(port, "select", JSON, pick).statusCode());

            UUID saved = repository.find(UUID.fromString(batchId)).orElseThrow().selectedStoryId();
            assertEquals(storyId, saved.toString());

            JsonNode recent = json.readTree(get(port, "recent").body());
            assertEquals(storyId, recent.path(0).path("selectedStoryId").asText());
        });
    }

    @Test
    void explainsBadRequestsWithATraceId() throws Exception {
        withServer((port, repository) -> {
            HttpResponse<String> empty = post(port, "create", JSON, "{\"idea\": \"  \"}");

            assertEquals(400, empty.statusCode());
            assertTrue(empty.body().contains("The idea is empty"));
            assertTrue(empty.body().contains("traceId"));
            assertEquals(400, post(port, "create", JSON, "not json").statusCode());
        });
    }

    @Test
    void refusesPlainFormPostsFromOtherWebsites() throws Exception {
        withServer((port, repository) ->
                assertEquals(400, post(port, "create", "text/plain", "{\"idea\": \"A boy\"}").statusCode()));
    }

    private static void withServer(Check check) throws Exception {
        JsonModel model = new JsonModel(
                TextModelFactory.create(new Settings(Map.of("KATHAREEL_PROVIDER", "sample"))));
        StoryRepository repository = new InMemoryStoryRepository();
        WebServer server = new WebServer(0);
        new StoryApi(
                new CreateStories(new StoryWriter(model), new StoryJudge(model), repository),
                new SelectStory(repository),
                repository).addTo(server);
        server.start();
        try {
            check.run(server.port(), repository);
        } finally {
            server.stop();
        }
    }

    private static HttpResponse<String> post(int port, String action, String contentType, String body)
            throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/stories/" + action))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> get(int port, String action) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/stories/" + action))
                .build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    private interface Check {
        void run(int port, StoryRepository repository) throws Exception;
    }
}
