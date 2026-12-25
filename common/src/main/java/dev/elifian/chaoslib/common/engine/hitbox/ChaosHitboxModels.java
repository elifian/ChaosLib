package dev.elifian.chaoslib.common.engine.hitbox;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearanceProvider;
import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.cache.object.GeoCube;
import dev.elifian.chaoslib.common.cache.object.GeoQuad;
import dev.elifian.chaoslib.common.cache.object.GeoVertex;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.loading.GeoModelLoader;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Headless bone poses of geo models for hitboxes, evaluated the same way on the client and the dedicated server
 * without a renderer.
 */
public final class ChaosHitboxModels {
    private static final Map<ResourceLocation, ModelEntry> MODELS = new HashMap<>();
    private static final Map<Level, Long2ObjectOpenHashMap<CycleState>> CYCLES = new WeakHashMap<>();
    private static final long IDLE_CYCLE_EVICT_TICKS = 600L;

    private ChaosHitboxModels() {
    }

    public static void invalidateCaches() {
        synchronized (MODELS) {
            MODELS.clear();
        }
    }

    /** Posed bones of the model at the clip time, by bone name; the matrices carry rest-pose model space to posed. */
    public static Map<String, PosedBone> pose(Level level, ResourceLocation modelId, @Nullable ResourceLocation animationId, @Nullable String clipName, double seconds) {
        ResourceManager resources = level.getServer() != null ? level.getServer().getResourceManager() : null;
        ModelEntry entry;
        synchronized (MODELS) {
            entry = MODELS.computeIfAbsent(modelId, id -> loadModel(id, resources));
        }
        BakedGeoModel model = entry.model();
        synchronized (model) {
            model.resetPose();
            if (animationId != null && clipName != null) applyClip(model, animationId, clipName, seconds, resources);
            Map<String, PosedBone> bones = new HashMap<>();
            Matrix4f identity = new Matrix4f();
            for (GeoBone root : model.topLevelBones()) collect(root, identity, entry.bounds(), bones);
            model.resetPose();
            return bones;
        }
    }

    /**
     * Clip time of a retained block's appearance: looping clips run on the shared tick clock, triggered ones ease
     * toward {@link ChaosRetainedAppearanceProvider#getAnimationCycle} at the appearance's speed.
     */
    public static double retainedSeconds(Level level, BlockPos pos, BlockState state, ChaosRetainedAppearanceProvider block, ChaosRetainedAppearance appearance) {
        if (appearance.animation() == null || appearance.clip() == null) return 0.0d;
        GeoAnimationData.AnimationClip clip = animation(level, appearance.animation()).get(appearance.clip());
        if (clip == null) return 0.0d;
        return clip.lengthSeconds() * retainedCycle(level, pos, state, block, appearance);
    }

    private static float retainedCycle(Level level, BlockPos pos, BlockState state, ChaosRetainedAppearanceProvider block, ChaosRetainedAppearance appearance) {
        long tick = ChaosTicks.of(level);
        if (!appearance.triggered()) {
            float phase = appearance.phaseByPosition() ? phase(pos) : 0.0f;
            float cycle = tick * 0.05f * appearance.animationSpeed() + phase;
            return cycle - (float) Math.floor(cycle);
        }
        float target = Mth.clamp(block.getAnimationCycle(level, pos, state), 0.0f, 1.0f);
        Long2ObjectOpenHashMap<CycleState> states;
        synchronized (CYCLES) {
            states = CYCLES.computeIfAbsent(level, ignored -> new Long2ObjectOpenHashMap<>());
        }
        synchronized (states) {
            if ((tick & 255L) == 0L) states.values().removeIf(entry -> tick - entry.tick > IDLE_CYCLE_EVICT_TICKS && entry.cycle == entry.target);
            CycleState cycle = states.get(pos.asLong());
            if (cycle == null) {
                states.put(pos.asLong(), new CycleState(target, target, tick));
                return target;
            }
            cycle.advance(tick, appearance.animationSpeed());
            cycle.target = target;
            return cycle.cycle;
        }
    }

    private static float phase(BlockPos pos) {
        int hash = pos.getX() * 73428767 ^ pos.getY() * 912931 ^ pos.getZ() * 42317861;
        return (hash & 0xFFFF) / 65536.0f;
    }

    private static GeoAnimationData animation(Level level, ResourceLocation animationId) {
        return level.getServer() == null ? GeoAnimationLoader.load(animationId) : GeoAnimationLoader.load(animationId, level.getServer().getResourceManager());
    }

    private static void applyClip(BakedGeoModel model, ResourceLocation animationId, String clipName, double seconds, @Nullable ResourceManager resources) {
        GeoAnimationData animation = resources == null ? GeoAnimationLoader.load(animationId) : GeoAnimationLoader.load(animationId, resources);
        GeoAnimationData.AnimationClip clip = animation.get(clipName);
        if (clip == null) return;
        double time = clip.loop() && clip.lengthSeconds() > 0.0f ? seconds % clip.lengthSeconds() : seconds;
        GeoAnimationRuntime.applyClipPose(animation, clipName, (float) time, model.boneIndex()::get);
    }

    private static void collect(GeoBone bone, Matrix4f parent, Map<String, AABB> bounds, Map<String, PosedBone> result) {
        Matrix4f matrix = new Matrix4f(parent)
                .translate(-bone.getPosX() / 16.0f, bone.getPosY() / 16.0f, bone.getPosZ() / 16.0f)
                .translate(bone.getPivotX() / 16.0f, bone.getPivotY() / 16.0f, bone.getPivotZ() / 16.0f)
                .rotateZ(bone.getRotZ())
                .rotateY(bone.getRotY())
                .rotateX(bone.getRotX())
                .scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ())
                .translate(-bone.getPivotX() / 16.0f, -bone.getPivotY() / 16.0f, -bone.getPivotZ() / 16.0f);
        AABB local = bounds.get(bone.getName());
        if (local != null) result.put(bone.getName(), new PosedBone(matrix, local));
        for (GeoBone child : bone.getChildBones()) collect(child, matrix, bounds, result);
    }

    private static ModelEntry loadModel(ResourceLocation resource, @Nullable ResourceManager resources) {
        BakedGeoModel model = resources == null ? GeoModelLoader.load(resource) : GeoModelLoader.load(resource, resources);
        Map<String, AABB> bounds = new HashMap<>();
        for (GeoBone root : model.topLevelBones()) collectBounds(root, bounds);
        return new ModelEntry(model, Map.copyOf(bounds));
    }

    private static void collectBounds(GeoBone bone, Map<String, AABB> bounds) {
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        for (GeoCube cube : bone.getCubes()) {
            for (GeoQuad quad : cube.quads()) {
                if (quad == null) continue;
                for (GeoVertex vertex : quad.vertices()) {
                    minX = Math.min(minX, vertex.x());
                    minY = Math.min(minY, vertex.y());
                    minZ = Math.min(minZ, vertex.z());
                    maxX = Math.max(maxX, vertex.x());
                    maxY = Math.max(maxY, vertex.y());
                    maxZ = Math.max(maxZ, vertex.z());
                }
            }
        }
        if (minX <= maxX) bounds.put(bone.getName(), new AABB(minX, minY, minZ, maxX, maxY, maxZ));
        for (GeoBone child : bone.getChildBones()) collectBounds(child, bounds);
    }

    /**
     * @param restToPosed carries rest-pose model space, in blocks, to the posed bone
     * @param restBounds the bone's cubes in rest-pose model space, in blocks
     */
    public record PosedBone(Matrix4f restToPosed, AABB restBounds) {
    }

    private record ModelEntry(BakedGeoModel model, Map<String, AABB> bounds) {
    }

    private static final class CycleState {
        private float cycle;
        private float target;
        private long tick;

        private CycleState(float cycle, float target, long tick) {
            this.cycle = cycle;
            this.target = target;
            this.tick = tick;
        }

        private void advance(long currentTick, float speed) {
            long elapsed = Math.max(0L, currentTick - this.tick);
            float step = elapsed * 0.05f * speed;
            if (this.cycle < this.target) this.cycle = Math.min(this.target, this.cycle + step);
            else if (this.cycle > this.target) this.cycle = Math.max(this.target, this.cycle - step);
            this.tick = currentTick;
        }
    }
}
