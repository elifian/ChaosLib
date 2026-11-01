package dev.elifian.chaoslib.common.engine.block;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.loading.FileLoader;
import dev.elifian.chaoslib.common.util.IdentifierUtil;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

public final class ChaosRetainedAppearanceLoader {
    private static final String FOLDER = "retained_appearances";
    private static final String SUFFIX = ".json";

    private ChaosRetainedAppearanceLoader() {
    }

    public static Map<ResourceLocation, AppearanceOverride> loadAll(ResourceManager resourceManager) {
        Map<ResourceLocation, AppearanceOverride> result = new HashMap<>();
        for (ResourceLocation resourceId : resourceManager.listResources(FOLDER, path -> path.getPath().endsWith(SUFFIX)).keySet()) {
            ResourceLocation blockId = toBlockId(resourceId);
            try (InputStreamReader reader = new InputStreamReader(FileLoader.openResource(resourceId, resourceManager), StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                result.put(blockId, parseOverride(json, blockId.getNamespace()));
            } catch (Exception exception) {
                ChaosLib.LOGGER.error("Failed to load retained appearance override {}, ignoring it", resourceId, exception);
            }
        }
        return Map.copyOf(result);
    }

    private static AppearanceOverride parseOverride(JsonObject json, String defaultNamespace) {
        if (!json.has("variants")) {
            return new AppearanceOverride(List.of(new Variant(Map.of(), parse(json, defaultNamespace))));
        }
        List<Variant> variants = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : GsonHelper.getAsJsonObject(json, "variants").entrySet()) {
            variants.add(new Variant(parseProperties(entry.getKey()), parse(entry.getValue().getAsJsonObject(), defaultNamespace)));
        }
        return new AppearanceOverride(List.copyOf(variants));
    }

    private static Map<String, String> parseProperties(String key) {
        Map<String, String> properties = new HashMap<>();
        for (String pair : key.split(",")) {
            if (pair.isBlank()) continue;
            int equals = pair.indexOf('=');
            if (equals < 0) throw new IllegalStateException("Invalid variant property \"" + pair + "\"");
            properties.put(pair.substring(0, equals).trim(), pair.substring(equals + 1).trim());
        }
        return Map.copyOf(properties);
    }

    public record Variant(Map<String, String> properties, ChaosRetainedAppearance appearance) {
        boolean matches(BlockState state) {
            for (Map.Entry<String, String> entry : this.properties.entrySet()) {
                Property<?> property = state.getBlock().getStateDefinition().getProperty(entry.getKey());
                if (property == null || !valueName(state, property).equals(entry.getValue())) return false;
            }
            return true;
        }

        private static <T extends Comparable<T>> String valueName(BlockState state, Property<T> property) {
            return property.getName(state.getValue(property));
        }
    }

    public record AppearanceOverride(List<Variant> variants) {
        @Nullable
        public ChaosRetainedAppearance resolve(BlockState state) {
            for (Variant variant : this.variants) {
                if (variant.matches(state)) return variant.appearance();
            }
            return null;
        }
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

        return new ChaosRetainedAppearance(model, texture, animation, clip, animationSpeed, boundingRadius, tint, phaseByPosition, animateInHand, occludesNeighbors, triggered, parseRoot(json));
    }

    private static Matrix4fc parseRoot(JsonObject json) {
        if (!json.has("root_rotation")) return ChaosRetainedAppearance.IDENTITY_ROOT;
        float[] rotation = parseVector(json, "root_rotation");
        float[] pivot = json.has("root_pivot") ? parseVector(json, "root_pivot") : new float[] {0.5f, 0.5f, 0.5f};
        return new Matrix4f()
                .translate(pivot[0], pivot[1], pivot[2])
                .rotateXYZ((float) Math.toRadians(rotation[0]), (float) Math.toRadians(rotation[1]), (float) Math.toRadians(rotation[2]))
                .translate(-pivot[0], -pivot[1], -pivot[2]);
    }

    private static float[] parseVector(JsonObject json, String key) {
        JsonArray array = GsonHelper.getAsJsonArray(json, key);
        if (array.size() != 3) throw new IllegalStateException("\"" + key + "\" must have exactly 3 numbers");
        return new float[] {array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
    }

    private static ResourceLocation parseId(String raw, String defaultNamespace) {
        int colon = raw.indexOf(':');
        return colon < 0 ? IdentifierUtil.id(defaultNamespace, raw) : IdentifierUtil.parse(raw);
    }

    private static int parseTint(String raw) {
        String hex = raw.startsWith("#") ? raw.substring(1) : raw;
        long value = Long.parseLong(hex, 16);
        if (hex.length() <= 6) value = (value << 8) | 0xFFL;
        return (int) value;
    }
}
