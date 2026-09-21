package dev.elifian.chaoslib.engine.block;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.loading.FileLoader;
import dev.elifian.chaoslib.util.IdentifierUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads {@code assets/&lt;namespace&gt;/volumes/&lt;path&gt;.json} resources, the data-driven counterpart of
 * {@link ChaosRetainedBlock#getVolumeAppearance(net.minecraft.world.level.block.state.BlockState)}.
 *
 * <p>Each file overrides the appearance of exactly one block: a resource at {@code volumes/foo/bar.json} in
 * namespace {@code ns} overrides the block {@code ns:foo/bar}, mirroring how {@code blockstates/foo/bar.json}
 * targets the same block. Resource pack authors and modpack makers can therefore restyle a
 * {@link ChaosRetainedBlock} - swap its model, texture or animation clip - without touching Java, the same way
 * they already restyle any other block. A block with no matching file keeps whatever its Java implementation
 * returns; the file is a pure override layer, not a requirement.
 *
 * <h2>Format</h2>
 * <pre>{@code
 * {
 *   "model": "geo/example_animated_entity.geo.json",
 *   "texture": "textures/entity/example_animated_entity.png",
 *   "animation": "animations/example_animated_entity.animation.json",
 *   "clip": "animation.example_animated_entity.idle",
 *   "animation_speed": 1.0,
 *   "bounding_radius": 1.5,
 *   "tint": "#FFFFFFFF",
 *   "phase_by_position": true,
 *   "animate_in_hand": true,
 *   "occludes_neighbors": false
 * }
 * }</pre>
 * {@code model}, {@code texture} and {@code bounding_radius} are required. {@code animation}/{@code clip} are
 * either both present (looping or one-shot clip, selected by the clip's own {@code loop} flag) or both absent
 * (fixed pose). {@code model}, {@code texture} and {@code animation} accept a bare path, which resolves
 * against the file's own namespace rather than {@code minecraft}. {@code animate_in_hand} defaults to
 * whether a clip is present; set it to {@code false} to freeze the model at its rest pose when held, on the
 * ground, in an item frame or in a GUI slot while still animating in the world. Position, rotation and scale
 * for those item contexts are not configured here - they come from the item model's own {@code display}
 * entries, the same as any other item. {@code occludes_neighbors} defaults to {@code false}; set it to
 * {@code true} only for a full, axis-aligned unit cube model, to let touching faces between two such
 * blocks be culled instead of drawn.
 */
public final class ChaosRetainedAppearanceLoader {
    private static final String FOLDER = "volumes";
    private static final String SUFFIX = ".json";

    private ChaosRetainedAppearanceLoader() {
    }

    /** Scans every registered resource pack for volume appearance overrides. */
    public static Map<ResourceLocation, ChaosRetainedAppearance> loadAll(ResourceManager resourceManager) {
        Map<ResourceLocation, ChaosRetainedAppearance> result = new HashMap<>();
        for (ResourceLocation resourceId : resourceManager.listResources(FOLDER, path -> path.getPath().endsWith(SUFFIX)).keySet()) {
            ResourceLocation blockId = toBlockId(resourceId);
            try (InputStreamReader reader = new InputStreamReader(
                    FileLoader.openResource(resourceId, resourceManager), StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                result.put(blockId, parse(json, blockId.getNamespace()));
            } catch (Exception exception) {
                ChaosLib.LOGGER.error("Failed to load volume appearance override {}, ignoring it", resourceId, exception);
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
            // No alpha channel supplied: treat the colour as fully opaque.
            value = (value << 8) | 0xFFL;
        }
        return (int) value;
    }
}
