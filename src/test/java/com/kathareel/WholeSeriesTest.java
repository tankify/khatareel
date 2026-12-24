package com.kathareel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kathareel.config.Settings;
import com.kathareel.database.Database;
import com.kathareel.database.TestDatabase;
import com.kathareel.tool.CommandLineTool;
import com.kathareel.web.WebServer;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The functional test of the whole product: signs in, types an idea, picks a story, and with one click gets a real
 * MP4 for every episode. Models are samples; the database, jobs, web server and FFmpeg are real.
 */
class WholeSeriesTest {

    private static final Duration TIME_LIMIT = Duration.ofMinutes(5);

    @Test
    void anIdeaBecomesOneVideoPerEpisode() {
        Settings settings = sampleSettings();
        assumeTrue(CommandLineTool.find(settings.commandFolders(), "ffmpeg").isPresent(), "FFmpeg is not installed");
        TestDatabase.use(database -> {
            try {
                run(settings, database);
            } catch (IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static void run(Settings settings, Database database) throws IOException, InterruptedException {
        var folder = Files.createTempDirectory("kathareel-data");
        Features features = new Features(settings, database, folder, Monitoring.create(settings, database, folder));
        WebServer server = new WebServer(0, features.gate());
        features.forTheWeb().forEach(feature -> feature.addTo(server));
        server.start();
        features.jobs().start();
        try {
            Browser browser = new Browser(server.port());
            browser.signIn();
            JsonNode batch = browser.post("/api/stories/create", Map.of("idea", "Yuvraj asks for cricket tips"));
            String batchId = batch.path("id").asText();
            String storyId = batch.path("stories").path(0).path("id").asText();
            browser.post("/api/stories/select", Map.of("batchId", batchId, "storyId", storyId));

            browser.makeAndWait("/api/productions/series", Map.of("batchId", batchId));

            JsonNode episodes = browser.get("/api/episodes?storyId=" + storyId).path("episodes");
            assertEquals(3, episodes.size());
            for (JsonNode episode : episodes) {
                assertVideoIsGood(browser, episode.path("id").asText());
            }
            assertOneVoicePerSpeaker(browser, episodes);
            assertOnlyTheChangedPartIsMadeAgain(browser, episodes.path(0).path("id").asText());
        } finally {
            features.jobs().stop();
            server.stop();
        }
    }

    private static void assertVideoIsGood(Browser browser, String episodeId) throws IOException, InterruptedException {
        JsonNode video = browser.get("/api/video?episodeId=" + episodeId);
        assertTrue(video.path("current").asBoolean());
        int planned = browser.get("/api/screenplay?episodeId=" + episodeId).path("totalSeconds").asInt() * 1000;
        assertTrue(video.path("milliseconds").asInt() >= planned);
        byte[] file = browser.file("/api/videos?name=" + video.path("file").asText());
        assertEquals("ftyp", new String(file, 4, 4));
    }

    private static void assertOneVoicePerSpeaker(Browser browser, JsonNode episodes)
            throws IOException, InterruptedException {
        Map<String, String> voices = new HashMap<>();
        for (JsonNode episode : episodes) {
            JsonNode roles = browser.get("/api/voices?episodeId=" + episode.path("id").asText()).path("roles");
            for (JsonNode role : roles) {
                String voice = role.path("voiceId").asText();
                assertEquals(voice, voices.getOrDefault(role.path("speaker").asText(), voice));
                voices.put(role.path("speaker").asText(), voice);
            }
        }
        assertTrue(voices.size() > 1);
        assertEquals(voices.size(), voices.values().stream().distinct().count());
    }

    /** A new line in one shot makes its voice and the video out of date. Making the episode again repairs both. */
    private static void assertOnlyTheChangedPartIsMadeAgain(Browser browser, String episodeId)
            throws IOException, InterruptedException {
        String oldFile = browser.get("/api/video?episodeId=" + episodeId).path("file").asText();
        JsonNode line = browser.get("/api/voices?episodeId=" + episodeId).path("lines").path(0);
        JsonNode shot = findShot(browser, episodeId, line.path("shotId").asText());
        browser.post("/api/screenplay/edit-shot", Map.of("episodeId", episodeId, "shotId", shot.path("id").asText(),
                "action", shot.path("action").asText(), "speaker", shot.path("speaker").asText(),
                "line", "A new line", "emotion", shot.path("emotion").asText(),
                "seconds", shot.path("seconds").asInt()));

        JsonNode outdated = browser.get("/api/video?episodeId=" + episodeId);
        assertFalse(outdated.path("current").asBoolean());
        assertTrue(outdated.path("missing").asText().contains("need a voice"));

        browser.makeAndWait("/api/productions/episode", Map.of("episodeId", episodeId));
        JsonNode repaired = browser.get("/api/video?episodeId=" + episodeId);
        assertTrue(repaired.path("current").asBoolean());
        assertFalse(repaired.path("file").asText().equals(oldFile));
    }

    private static JsonNode findShot(Browser browser, String episodeId, String shotId)
            throws IOException, InterruptedException {
        for (JsonNode scene : browser.get("/api/screenplay?episodeId=" + episodeId).path("scenes")) {
            for (JsonNode shot : scene.path("shots")) {
                if (shot.path("id").asText().equals(shotId)) {
                    return shot;
                }
            }
        }
        throw new IllegalStateException("No shot " + shotId);
    }

    private static Settings sampleSettings() {
        return new Settings(Map.of("KATHAREEL_PROVIDER", "sample", "KATHAREEL_VOICE_PROVIDER", "sample",
                "PATH", System.getenv().getOrDefault("PATH", "")));
    }

    /** Does what the web screen does. */
    private static final class Browser {

        private final ObjectMapper json = new ObjectMapper();
        private final HttpClient http = HttpClient.newHttpClient();
        private final String address;
        private String cookie = "";

        Browser(int port) {
            this.address = "http://localhost:" + port;
        }

        void signIn() throws IOException, InterruptedException {
            HttpResponse<byte[]> reply = send(postRequest("/api/session/sign-in",
                    Map.of("name", "Chirag", "password", "123456")));
            cookie = reply.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
        }

        JsonNode get(String path) throws IOException, InterruptedException {
            return json.readTree(file(path));
        }

        JsonNode post(String path, Map<String, Object> body) throws IOException, InterruptedException {
            return json.readTree(send(postRequest(path, body)).body());
        }

        byte[] file(String path) throws IOException, InterruptedException {
            return send(HttpRequest.newBuilder(URI.create(address + path))).body();
        }

        void makeAndWait(String path, Map<String, Object> body) throws IOException, InterruptedException {
            String jobId = post(path, body).path("id").asText();
            long end = System.nanoTime() + TIME_LIMIT.toNanos();
            while (System.nanoTime() < end) {
                for (JsonNode job : get("/api/jobs")) {
                    String status = job.path("status").asText();
                    if (job.path("id").asText().equals(jobId) && !List.of("WAITING", "RUNNING").contains(status)) {
                        assertEquals("DONE", status + job.path("error").asText());
                        return;
                    }
                }
                Thread.sleep(200);
            }
            throw new IllegalStateException("The job took too long");
        }

        private HttpRequest.Builder postRequest(String path, Map<String, Object> body) throws IOException {
            return HttpRequest.newBuilder(URI.create(address + path))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        }

        private HttpResponse<byte[]> send(HttpRequest.Builder request) throws IOException, InterruptedException {
            HttpResponse<byte[]> reply = http.send(request.header("Cookie", cookie).build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, reply.statusCode(), new String(reply.body()));
            return reply;
        }
    }
}
