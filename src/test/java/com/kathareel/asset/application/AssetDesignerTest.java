package com.kathareel.asset.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.asset.domain.Asset;
import com.kathareel.asset.domain.Cast;
import com.kathareel.asset.domain.SeriesScript;
import com.kathareel.asset.domain.SeriesScript.ScriptShot;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.picture.application.ImagePrompt;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AssetDesignerTest {

    private static final SeriesScript SCRIPT = new SeriesScript(UUID.randomUUID(), List.of(
            new ScriptShot(1, "Shivaji Park", "Arjun waves.", List.of("Arjun Rao")),
            new ScriptShot(2, "The nets", "He bats.", List.of("Arjun Rao"))));
    private static final String HERO = asset("CHARACTER", "Arjun Rao", "\"Arjun\"",
            "the man in the orange jersey", "Arjun is a tall man. Orange jersey.");
    private static final String PLACES = asset("PLACE", "Shivaji Park", "\"The nets\"", "the park", "Grass.");

    private final List<Prompt> sent = new ArrayList<>();
    private final List<ImagePrompt> drawn = new ArrayList<>();

    @Test
    void keepsNamesOutOfTheLookAndTheDrawing() {
        AssetDesigner designer = designerReplying(HERO + "," + PLACES);
        Asset hero = designer.design(SCRIPT).assets().get(0);

        designer.draw(hero, 1);

        assertEquals("Arjun Rao", hero.name());
        assertEquals("the man in the orange jersey is a tall man. Orange jersey.", hero.current().look());
        assertFalse(drawn.get(0).text().contains("Arjun"));
        assertTrue(drawn.get(0).text().contains("Test style"));
    }

    @Test
    void acceptsOneAssetForTwoNamesOfTheSamePlace() {
        Cast cast = designerReplying(HERO + "," + PLACES).design(SCRIPT);

        assertEquals(2, cast.assets().size());
        assertTrue(cast.assets().get(1).isCalled("the nets"));
    }

    @Test
    void asksAgainAndNamesWhatIsMissing() {
        designerReplying(HERO, HERO + "," + PLACES).design(SCRIPT);

        assertTrue(sent.get(1).instructions().contains("Shivaji Park (found 0), The nets (found 0)"));
    }

    @Test
    void asksAgainWhenALabelUsesTheName() {
        String named = asset("CHARACTER", "Arjun Rao", "\"Arjun\"", "Arjun in orange", "Orange jersey.");

        designerReplying(named + "," + PLACES, HERO + "," + PLACES).design(SCRIPT);

        assertTrue(sent.get(1).instructions().contains("without using the name"));
    }

    private AssetDesigner designerReplying(String... replies) {
        JsonModel model = new JsonModel(prompt -> {
            sent.add(prompt);
            return "{\"assets\": [" + replies[sent.size() - 1] + "]}";
        });
        return new AssetDesigner(model, prompt -> {
            drawn.add(prompt);
            return new byte[] {1};
        }, "Test style.");
    }

    private static String asset(String type, String name, String aliases, String label, String look) {
        return "{\"type\": \"" + type + "\", \"name\": \"" + name + "\", \"aliases\": [" + aliases
                + "], \"label\": \"" + label + "\", \"look\": \"" + look + "\"}";
    }
}
