package com.kathareel.frame.application;

import com.kathareel.frame.domain.FramePlan;
import com.kathareel.frame.domain.ShotAsset;
import com.kathareel.frame.domain.ShotAsset.Kind;
import com.kathareel.frame.domain.ShotToDraw;
import com.kathareel.picture.application.NameMask;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Works out which assets a shot needs and how to describe the picture. It uses no AI, so it never surprises. */
public final class FramePlanner {

    /** More references make the picture slower and mix up the characters. */
    private static final int MAX_REFERENCES = 4;

    private final String artStyle;

    public FramePlanner(String artStyle) {
        this.artStyle = artStyle;
    }

    /** @throws IllegalArgumentException if something in the shot has no asset, or an asset is not locked */
    public FramePlan plan(ShotToDraw shot, List<ShotAsset> assets) {
        List<ShotAsset> characters = shot.characters().stream()
                .map(name -> find(assets, Kind.CHARACTER, name))
                .toList();
        ShotAsset place = find(assets, Kind.PLACE, shot.place());
        List<ShotAsset> props = ofKind(assets, Kind.PROP).filter(isMentionedIn(shot.action())).toList();

        List<ShotAsset> references = Stream.of(characters, List.of(place), props)
                .flatMap(List::stream)
                .distinct()
                .limit(MAX_REFERENCES)
                .toList();
        requireLocked(references);
        return new FramePlan(describe(shot, references, assets, characters.size()), references);
    }

    private String describe(ShotToDraw shot, List<ShotAsset> references, List<ShotAsset> assets, int people) {
        NameMask mask = maskCharacters(assets);
        List<String> sentences = new ArrayList<>();
        for (int i = 0; i < references.size(); i++) {
            ShotAsset asset = references.get(i);
            sentences.add("Image " + (i + 1) + " shows " + asset.label() + ".");
        }
        sentences.add("Draw one new cartoon scene that uses them.");
        sentences.add("What happens: " + endWithDot(mask.hide(shot.action())));
        references.stream()
                .filter(asset -> asset.kind() == Kind.CHARACTER)
                .forEach(asset -> sentences.add("Keep " + asset.label()
                        + " exactly as in the reference: same face, hair, clothes and colours."));
        references.stream()
                .filter(asset -> asset.kind() == Kind.PLACE)
                .forEach(asset -> sentences.add("The background is " + asset.label()
                        + (shot.timeOfDay().isBlank() ? "." : ", " + shot.timeOfDay().toLowerCase() + " light.")));
        sentences.add(people == 0 ? "No people in the front." : "Draw each main person only once.");
        if (!shot.emotion().isBlank()) {
            sentences.add("Mood: " + endWithDot(shot.emotion()));
        }
        sentences.add("Style: " + artStyle);
        sentences.add("No text, no letters, no speech bubbles, no borders.");
        return String.join(" ", sentences);
    }

    private static NameMask maskCharacters(List<ShotAsset> assets) {
        Map<String, String> labels = new LinkedHashMap<>();
        ofKind(assets, Kind.CHARACTER)
                .forEach(asset -> asset.aliases().forEach(alias -> labels.put(alias, asset.label())));
        return new NameMask(labels);
    }

    private static ShotAsset find(List<ShotAsset> assets, Kind kind, String name) {
        return ofKind(assets, kind).filter(asset -> asset.isCalled(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException(name + " has no look yet. Go to Characters and places "
                        + "and find them again."));
    }

    private static Stream<ShotAsset> ofKind(List<ShotAsset> assets, Kind kind) {
        return assets.stream().filter(asset -> asset.kind() == kind);
    }

    private static Predicate<ShotAsset> isMentionedIn(String action) {
        return asset -> {
            Map<String, String> names = new LinkedHashMap<>();
            asset.aliases().forEach(alias -> names.put(alias, alias));
            return new NameMask(names).findsNameIn(action);
        };
    }

    private static void requireLocked(List<ShotAsset> references) {
        List<String> open = references.stream().filter(asset -> !asset.locked()).map(ShotAsset::name).toList();
        if (!open.isEmpty()) {
            throw new IllegalArgumentException("Lock these looks first: " + String.join(", ", open) + ".");
        }
    }

    private static String endWithDot(String text) {
        String clean = text.strip();
        return clean.endsWith(".") || clean.endsWith("!") || clean.endsWith("?") ? clean : clean + ".";
    }
}
