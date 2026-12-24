package com.kathareel.asset.application;

import com.kathareel.asset.domain.Asset;
import com.kathareel.asset.domain.AssetType;
import com.kathareel.asset.domain.Cast;
import com.kathareel.asset.domain.SeriesScript;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.PromptTemplate;
import com.kathareel.picture.application.ImageModel;
import com.kathareel.picture.application.ImagePrompt;
import com.kathareel.picture.application.ImagePrompt.Shape;
import com.kathareel.picture.application.NameMask;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Agent that decides how every character, place and prop looks, and draws a reference picture of each. */
public final class AssetDesigner {

    private static final PromptTemplate PROMPT = PromptTemplate.load("asset-designer-v1");
    private static final int MAX_PROPS = 6;

    private final JsonModel textModel;
    private final ImageModel imageModel;
    private final String artStyle;

    public AssetDesigner(JsonModel textModel, ImageModel imageModel, String artStyle) {
        this.textModel = textModel;
        this.imageModel = imageModel;
        this.artStyle = artStyle;
    }

    /** Writes one look for everything that must stay the same. */
    public Cast design(SeriesScript script) {
        Prompt prompt = PROMPT.fill(Map.of(
                "characters", String.join("\n", script.characters()),
                "places", String.join("\n", script.places()),
                "maxProps", String.valueOf(MAX_PROPS),
                "shots", script.shots().stream()
                        .map(shot -> "Episode " + shot.episode() + ", " + shot.place() + ": " + shot.action())
                        .collect(Collectors.joining("\n"))));
        return textModel.askWithRules(prompt, Reply.class, reply -> toCast(script, reply));
    }

    /** Draws the reference picture: only the asset, with nothing else that could confuse later pictures. */
    public byte[] draw(Asset asset, long seed) {
        String look = asset.current().look();
        String subject = switch (asset.type()) {
            case CHARACTER -> "Character design of one person, full body from head to shoes, standing and facing the "
                    + "viewer with relaxed arms, on a plain white background. " + look;
            case PLACE -> "An empty background scene with no people and no animals, seen from eye level. " + look;
            case PROP -> "One single object, centred on a plain white background, with no people and no hands. " + look;
        };
        Shape shape = asset.type() == AssetType.PLACE ? Shape.WIDE : Shape.SQUARE;
        return imageModel.draw(new ImagePrompt(
                subject + " Style: " + artStyle + " No text, no letters, no logos.", List.of(), shape, seed));
    }

    private static Cast toCast(SeriesScript script, Reply reply) {
        List<Draft> drafts = reply.assets() == null ? List.of() : reply.assets();
        List<Asset> assets = new ArrayList<>();
        assets.addAll(ofType(AssetType.CHARACTER, drafts).map(AssetDesigner::toCharacter).toList());
        assets.addAll(ofType(AssetType.PLACE, drafts).map(AssetDesigner::toAsset).toList());
        requireOneEach(AssetType.CHARACTER, script.characters(), assets);
        requireOneEach(AssetType.PLACE, script.places(), assets);
        assets.addAll(ofType(AssetType.PROP, drafts).limit(MAX_PROPS).map(AssetDesigner::toAsset).toList());
        return new Cast(script.storyId(), assets);
    }

    private static Stream<Draft> ofType(AssetType type, List<Draft> drafts) {
        return drafts.stream().filter(draft -> draft.type() == type);
    }

    private static Asset toAsset(Draft draft) {
        return Asset.create(draft.type(), draft.name(), draft.aliases(), draft.label(), draft.look());
    }

    /** Names never reach the image model, so a character's look and label must work without them. */
    private static Asset toCharacter(Draft draft) {
        Asset asset = toAsset(draft);
        String label = asset.current().label();
        NameMask mask = new NameMask(asset.aliases().stream()
                .collect(Collectors.toMap(Function.identity(), alias -> label, (first, second) -> first)));
        if (mask.findsNameIn(label)) {
            throw new IllegalArgumentException("The label of " + asset.name()
                    + " must describe the person without using the name.");
        }
        return asset.edit(label, mask.hide(asset.current().look()));
    }

    private static void requireOneEach(AssetType type, List<String> names, List<Asset> assets) {
        List<String> problems = new ArrayList<>();
        for (String name : names) {
            long matches = assets.stream().filter(asset -> asset.type() == type && asset.isCalled(name)).count();
            if (matches != 1) {
                problems.add(name + " (found " + matches + ")");
            }
        }
        if (!problems.isEmpty()) {
            throw new IllegalArgumentException("Each " + type + " in the list needs exactly one asset that has it as "
                    + "name or alias. Wrong for: " + String.join(", ", problems) + ".");
        }
    }

    /** What the model sends back. */
    record Reply(List<Draft> assets) {
    }

    record Draft(AssetType type, String name, List<String> aliases, String label, String look) {
    }
}
