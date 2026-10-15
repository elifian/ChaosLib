package dev.elifian.chaoslib.common.client.animation;

import dev.elifian.chaoslib.common.api.resource.ChaosResourcePaths;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.elifian.chaoslib.common.molang.MolangRuntime;
import dev.elifian.chaoslib.common.loading.FileLoader;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

import org.jetbrains.annotations.Nullable;

import java.io.InputStreamReader;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public final class GeoAnimationLoader {
    private static final Set<ResourceLocation> USED = ConcurrentHashMap.newKeySet();
    private static volatile ManagerCache primaryCache;
    private static volatile ManagerCache secondaryCache;
    private static Supplier<ResourceManager> clientResourceManager = () -> {
        throw new IllegalStateException("No client resource manager is registered");
    };

    private GeoAnimationLoader() {
    }

    public static GeoAnimationData load(ResourceLocation id) {
        return load(id, clientResourceManager.get());
    }

    public static void setClientResourceManager(Supplier<ResourceManager> supplier) {
        clientResourceManager = supplier;
    }

    public static GeoAnimationData load(ResourceLocation id, ResourceManager resourceManager) {
        USED.add(id);
        return cacheFor(resourceManager).computeIfAbsent(id, key -> read(key, resourceManager));
    }

    public static void clearCache() {
        synchronized (GeoAnimationLoader.class) {
            primaryCache = null;
            secondaryCache = null;
        }
    }

    private static Map<ResourceLocation, GeoAnimationData> cacheFor(ResourceManager resourceManager) {
        ManagerCache primary = primaryCache;
        if (primary != null && primary.owns(resourceManager)) {
            return primary.entries;
        }
        ManagerCache secondary = secondaryCache;
        if (secondary != null && secondary.owns(resourceManager)) {
            return secondary.entries;
        }

        synchronized (GeoAnimationLoader.class) {
            primary = primaryCache;
            if (primary != null && primary.owns(resourceManager)) {
                return primary.entries;
            }
            secondary = secondaryCache;
            if (secondary != null && secondary.owns(resourceManager)) {
                return secondary.entries;
            }
            ManagerCache created = new ManagerCache(resourceManager);
            secondaryCache = primary;
            primaryCache = created;
            return created.entries;
        }
    }

    private static final class ManagerCache {
        private final WeakReference<ResourceManager> manager;
        private final Map<ResourceLocation, GeoAnimationData> entries = new ConcurrentHashMap<>();

        private ManagerCache(ResourceManager manager) {
            this.manager = new WeakReference<>(manager);
        }

        private boolean owns(ResourceManager candidate) {
            return this.manager.get() == candidate;
        }
    }

    public static void preload(ResourceManager resourceManager) {
        for (ChaosResourcePaths.Folder folder : ChaosResourcePaths.animationFolders()) {
            for (ResourceLocation id : resourceManager.listResources(folder.path(),
                    path -> path.getPath().endsWith(folder.suffix())).keySet()) {
                load(id, resourceManager);
            }
        }
    }

    public static void preload(ResourceManager resourceManager, Iterable<ResourceLocation> ids) {
        for (ResourceLocation id : ids) {
            if (id != null) {
                load(id, resourceManager);
            }
        }
    }

    public static void preloadUsed(ResourceManager resourceManager) {
        preload(resourceManager, List.copyOf(USED));
    }

    private static GeoAnimationData read(ResourceLocation id, ResourceManager resourceManager) {
        try (InputStreamReader reader = new InputStreamReader(
                FileLoader.openResource(id, resourceManager), StandardCharsets.UTF_8)) {
            return parse(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to load Chaos animation resource " + id, exception);
        }
    }

    static GeoAnimationData parse(JsonObject root) {
        GeoAnimationData.Format format = root.has("geckolib_format_version")
                ? GeoAnimationData.Format.GECKOLIB
                : GeoAnimationData.Format.BEDROCK;
        JsonObject animationsJson = GsonHelper.getAsJsonObject(root, "animations");
        LinkedHashMap<String, GeoAnimationData.AnimationClip> animations = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> animationEntry : animationsJson.entrySet()) {
            JsonObject animationObject = animationEntry.getValue().getAsJsonObject();
            boolean loop = parseLoop(animationObject.get("loop"));
            float animationLength = animationObject.has("animation_length")
                    ? GsonHelper.getAsFloat(animationObject, "animation_length")
                    : 0.0f;
            LinkedHashMap<String, GeoAnimationData.BoneAnimation> bones = new LinkedHashMap<>();
            if (animationObject.has("bones")) {
                JsonObject bonesObject = GsonHelper.getAsJsonObject(animationObject, "bones");
                for (Map.Entry<String, JsonElement> boneEntry : bonesObject.entrySet()) {
                    JsonObject boneObject = boneEntry.getValue().getAsJsonObject();
                    GeoAnimationData.RelativeTo relativeTo = parseRelativeTo(boneObject.get("relative_to"));
                    bones.put(boneEntry.getKey(), new GeoAnimationData.BoneAnimation(
                            parseChannel(boneObject.get("position"), format),
                            parseChannel(boneObject.get("rotation"), format),
                            parseChannel(boneObject.get("scale"), format),
                            relativeTo
                    ));
                }
            }
            animations.put(animationEntry.getKey(), new GeoAnimationData.AnimationClip(loop, animationLength,
                    Map.copyOf(bones)));
        }
        return new GeoAnimationData(Map.copyOf(animations), format);
    }

    private static boolean parseLoop(@Nullable JsonElement loopElement) {
        if (loopElement == null || loopElement.isJsonNull()) {
            return false;
        }
        if (loopElement.isJsonPrimitive() && loopElement.getAsJsonPrimitive().isBoolean()) {
            return loopElement.getAsBoolean();
        }
        if (loopElement.isJsonPrimitive() && loopElement.getAsJsonPrimitive().isString()) {
            return !"false".equalsIgnoreCase(loopElement.getAsString());
        }
        return false;
    }

    private static @Nullable GeoAnimationData.Channel parseChannel(@Nullable JsonElement channelElement,
            GeoAnimationData.Format format) {
        if (channelElement == null || channelElement.isJsonNull()) {
            return null;
        }
        if (channelElement.isJsonArray() || channelElement.isJsonPrimitive()) {
            return GeoAnimationData.Channel.constant(parseVectorExpression(channelElement));
        }

        JsonObject object = channelElement.getAsJsonObject();
        if (object.has("vector") || object.has("post") || object.has("pre")) {
            GeoAnimationData.Keyframe keyframe = parseKeyframe(0.0f, object, format);
            return GeoAnimationData.Channel.constant(keyframe.post());
        }

        ArrayList<GeoAnimationData.Keyframe> keyframes = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            if (!isKeyframeTimestamp(entry.getKey())) {
                continue;
            }
            keyframes.add(parseKeyframe(Float.parseFloat(entry.getKey()), entry.getValue(), format));
        }
        return keyframes.isEmpty() ? null : GeoAnimationData.Channel.keyframes(keyframes);
    }

    private static GeoAnimationData.Keyframe parseKeyframe(float timeSeconds, JsonElement element,
            GeoAnimationData.Format format) {
        if (element.isJsonArray()) {
            GeoAnimationData.VectorExpression vector = parseVectorExpression(element);
            return new GeoAnimationData.Keyframe(timeSeconds, vector, vector, vector, vector,
                    GeoAnimationData.LerpMode.LINEAR, null);
        }
        if (element.isJsonPrimitive()) {
            GeoAnimationData.VectorExpression vector = parseVectorExpression(element);
            return new GeoAnimationData.Keyframe(timeSeconds, vector, vector, vector, vector,
                    GeoAnimationData.LerpMode.LINEAR, null);
        }

        JsonObject object = element.getAsJsonObject();
        GeoAnimationData.VectorExpression vector = parseKeyframeVector(object, format);
        if (format == GeoAnimationData.Format.GECKOLIB) {
            GeoAnimationData.Easing easing = object.has("vector") ? parseEasing(object) : null;
            return new GeoAnimationData.Keyframe(
                    timeSeconds,
                    vector,
                    vector,
                    vector,
                    vector,
                    GeoAnimationData.LerpMode.LINEAR,
                    easing
            );
        }

        GeoAnimationData.VectorExpression pre = object.has("pre") ? parseVectorExpression(object.get("pre")) : vector;
        GeoAnimationData.VectorExpression post = object.has("post") ? parseVectorExpression(object.get("post"))
                : vector;
        GeoAnimationData.VectorExpression leftBezier = object.has("left_bezier")
                ? parseVectorExpression(object.get("left_bezier")) : pre;
        GeoAnimationData.VectorExpression rightBezier = object.has("right_bezier")
                ? parseVectorExpression(object.get("right_bezier")) : post;
        GeoAnimationData.LerpMode lerpMode = object.has("lerp_mode")
                ? parseLerpMode(GsonHelper.getAsString(object, "lerp_mode"))
                : GeoAnimationData.LerpMode.LINEAR;
        GeoAnimationData.Easing easing = parseEasing(object);
        return new GeoAnimationData.Keyframe(timeSeconds, pre, post, leftBezier, rightBezier, lerpMode, easing);
    }

    private static GeoAnimationData.VectorExpression parseKeyframeVector(JsonObject object,
            GeoAnimationData.Format format) {
        if (object.has("vector")) {
            return parseVectorExpression(object.get("vector"));
        }

        if (format == GeoAnimationData.Format.GECKOLIB) {
            if (object.has("pre")) {
                return parseVectorExpression(object.get("pre"));
            }
            if (object.has("post")) {
                return parseVectorExpression(object.get("post"));
            }
        }

        if (object.has("post")) {
            return parseVectorExpression(object.get("post"));
        }

        if (object.has("pre")) {
            return parseVectorExpression(object.get("pre"));
        }

        throw new IllegalArgumentException("Animation keyframe is missing vector/pre/post: " + object);
    }

    private static GeoAnimationData.LerpMode parseLerpMode(String rawMode) {
        return switch (rawMode.toLowerCase(Locale.ROOT)) {
            case "step" -> GeoAnimationData.LerpMode.STEP;
            case "smooth", "catmullrom" -> GeoAnimationData.LerpMode.SMOOTH;
            case "bezier" -> GeoAnimationData.LerpMode.BEZIER;
            default -> GeoAnimationData.LerpMode.LINEAR;
        };
    }

    private static GeoAnimationData.VectorExpression parseVectorExpression(JsonElement element) {
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("vector")) {
                return parseVectorExpression(object.get("vector"));
            }
        }

        if (element.isJsonPrimitive()) {
            MolangRuntime.MolangExpression scalar = parseScalarExpression(element);
            return new GeoAnimationData.VectorExpression(scalar, scalar, scalar);
        }

        List<JsonElement> elements = new ArrayList<>(3);
        element.getAsJsonArray().forEach(elements::add);
        if (elements.size() != 3) {
            throw new IllegalArgumentException("Animation vector must have exactly 3 components");
        }
        return new GeoAnimationData.VectorExpression(
                parseScalarExpression(elements.get(0)),
                parseScalarExpression(elements.get(1)),
                parseScalarExpression(elements.get(2))
        );
    }

    private static MolangRuntime.MolangExpression parseScalarExpression(JsonElement element) {
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            return MolangRuntime.constant(element.getAsDouble());
        }
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            String raw = element.getAsString().trim();
            if (raw.isEmpty() || "-".equals(raw)) {
                return MolangRuntime.constant(0.0);
            }
            return MolangRuntime.parse(raw);
        }
        throw new IllegalArgumentException("Unsupported animation expression: " + element);
    }

    private static boolean isKeyframeTimestamp(String key) {
        if (key == null) {
            return false;
        }
        try {
            Float.parseFloat(key);
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private static @Nullable GeoAnimationData.Easing parseEasing(JsonObject object) {
        if (!object.has("easing")) {
            return null;
        }

        String type = GsonHelper.getAsString(object, "easing").trim();
        if (type.isEmpty()) {
            return null;
        }

        List<MolangRuntime.MolangExpression> args = Collections.emptyList();
        if (object.has("easingArgs")) {
            ArrayList<MolangRuntime.MolangExpression> parsed = new ArrayList<>();
            object.getAsJsonArray("easingArgs").forEach(arg -> parsed.add(parseScalarExpression(arg)));
            args = List.copyOf(parsed);
        }

        return new GeoAnimationData.Easing(type, args);
    }

    private static GeoAnimationData.RelativeTo parseRelativeTo(@Nullable JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return GeoAnimationData.RelativeTo.LOCAL;
        }

        JsonObject object = element.getAsJsonObject();
        return new GeoAnimationData.RelativeTo(
                parseSpace(object, "position"),
                parseSpace(object, "rotation"),
                parseSpace(object, "scale")
        );
    }

    private static GeoAnimationData.Space parseSpace(JsonObject object, String key) {
        if (!object.has(key)) {
            return GeoAnimationData.Space.LOCAL;
        }

        String value = GsonHelper.getAsString(object, key, "local").trim().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "entity" -> GeoAnimationData.Space.ENTITY;
            default -> GeoAnimationData.Space.LOCAL;
        };
    }
}
