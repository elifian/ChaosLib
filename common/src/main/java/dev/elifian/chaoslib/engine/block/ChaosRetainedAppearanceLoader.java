package dev.elifian.chaoslib.engine.block;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.loading.FileLoader;
import dev.elifian.chaoslib.util.IdentifierUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public final class ChaosRetainedAppearanceLoader {
    private static final String FOLDER = "myriad";
    private static final String SUFFIX = ".json";

    private ChaosRetainedAppearanceLoader() {
    }

    public static Map<ResourceLocation, ChaosRetainedAppearance> loadAll(ResourceManager resourceManager) {
        Map<ResourceLocation, ChaosRetainedAppearance> result = new HashMap<>();
        for (ResourceLocation resourceId : resourceManager.listResources(FOLDER, path -> path.getPath().endsWith(SUFFIX)).keySet()) {
            ResourceLocation blockId = toBlockId(resourceId);
            try (InputStreamReader reader = new InputStreamReader(
                    FileLoader.openResource(resourceId, resourceManager), StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                result.put(blockId, parse(json, blockId.getNamespace()));
            } catch (Exception exception) {
                ChaosLib.LOGGER.error("Failed to load retained appearance override {}, ignoring it", resourceId, exception);
            }
        }
        return Map.copyOf(result);
    }

    private static ResourceLocation toBlockId(ResourceLocation resourceId) {
        String path = resourceId.getPath();
        String trimmed = path.substring(FOLDER.length() + 1, path.length() - SUFFIX.length());
        return IdentifierUtil.id(resourceId.getNamespace(), trimmed);
    }

    static ChaosRetainedAppearance parse(JsonObject json, String defaultNamespace) {
        ResourceLocation model = parseId(GsonHelper.getAsString(json, "model"), defaultNamespace);
        ResourceLocation texture = parseId(GsonHelper.getAsString(json, "texture"), defaultNamespace);
        boolean hasAnimation = json.has("animation");
        boolean hasClip = json.has("clip");
        if (hasAnimation != hasClip) {
            throw new IllegalStateException("\"animation\" and \"clip\" must both be present or both be absent");
        }

        ResourceLocation animation = hasAnimation ? parseId(GsonHelper.getAsString(json, "animation"), defaultNamespace) : null;
        String clip = hasClip ? GsonHelper.getAsString(json, "clip") : null;
        float animationSpeed = GsonHelper.getAsFloat(json, "animation_speed", 1.0f);
        float boundingRadius = GsonHelper.getAsFloat(json, "bounding_radius");
        int tint = json.has("tint") ? parseTint(GsonHelper.getAsString(json, "tint")) : ChaosRetainedAppearance.NO_TINT;
        boolean phaseByPosition = GsonHelper.getAsBoolean(json, "phase_by_position", animation != null);

        boolean animateInHand = GsonHelper.getAsBoolean(json, "animate_in_hand", animation != null);
        boolean occludesNeighbors = GsonHelper.getAsBoolean(json, "occludes_neighbors", false);
        boolean triggered = GsonHelper.getAsBoolean(json, "triggered", false);

        return new ChaosRetainedAppearance(
                model, texture, animation, clip, animationSpeed, boundingRadius, tint, phaseByPosition,
                animateInHand, occludesNeighbors, triggered);
    }

    private static ResourceLocation parseId(String raw, String defaultNamespace) {
        int colon = raw.indexOf(':');
        return colon < 0
                ? IdentifierUtil.id(defaultNamespace, raw)
                : IdentifierUtil.parse(raw);
    }

    private static int parseTint(String raw) {
        String hex = raw.startsWith("#") ? raw.substring(1) : raw;
        long value = Long.parseLong(hex, 16);
        if (hex.length() <= 6) {
            value = (value << 8) | 0xFFL;
        }
        return (int) value;
    }
}
