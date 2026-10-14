package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedCollisionSettings;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.cache.object.GeoCube;
import dev.elifian.chaoslib.common.cache.object.GeoQuad;
import dev.elifian.chaoslib.common.cache.object.GeoVertex;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.loading.GeoModelLoader;
import dev.elifian.chaoslib.common.multipart.collision.GeoMultipartCollisionSolver;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartHitboxMath;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

public final class ChaosRetainedBlockCollision {
    private static final Map<ResourceLocation, ModelEntry> MODELS = new HashMap<>();
    private static final Map<Level, Long2ObjectOpenHashMap<AnimationState>> ANIMATIONS = new WeakHashMap<>();
    private static final Map<Entity, RiderState> RIDERS = new WeakHashMap<>();

    private static final long IDLE_ANIMATION_EVICT_TICKS = 600L;

    private ChaosRetainedBlockCollision() {
    }

    public static void invalidateCaches() {
        synchronized (MODELS) {
            MODELS.clear();
        }
        ChaosAnimatedCollisionBlocks.invalidate();
    }


    public static List<VoxelShape> appendCollisionShapes(
            Level level, Entity entity, AABB searchBox, List<VoxelShape> vanillaShapes) {
        List<Part> parts = collectParts(level, searchBox);
        if (parts.isEmpty()) {
            return vanillaShapes;
        }
        ArrayList<VoxelShape> result = new ArrayList<>(vanillaShapes.size() + parts.size());
        result.addAll(vanillaShapes);
        for (Part part : parts) {
            result.add(new ChaosRetainedBlockVoxelShape(part));
        }
        return result;
    }

    public static List<Part> collectParts(Level level, AABB searchBox) {
        ArrayList<Part> result = new ArrayList<>(0);
        ChaosAnimatedCollisionBlocks.forEachNear(level, searchBox, (pos, state, retained) -> {
            for (Part part : resolve(level, pos, state, retained)) {
                if (part.enclosingBox().intersects(searchBox)) {
                    result.add(part);
                }
            }
        });
        return result.isEmpty() ? List.of() : List.copyOf(result);
    }

    public static void carryStandingEntity(Entity entity) {
        Level level = entity.level();
        if (level.isClientSide() || ChaosAnimatedCollisionBlocks.isEmpty() || entity instanceof Player
                || entity.isPassenger() || entity.noPhysics || entity.isSpectator()) {
            return;
        }
        RiderState previous = RIDERS.get(entity);
        Part support = null;
        if (previous != null) {
            support = resolvePart(level, previous.blockPos(), previous.partName())
                    .filter(part -> GeoMultipartCollisionSolver.hasSupportFootprint(entity.getBoundingBox(),
                            part.enclosingBox()))
                    .orElse(null);
        }
        if (support == null) {
            support = findSupportingPart(level, entity.getBoundingBox());
        }
        if (support == null || !carries(level, support, entity)) {
            RIDERS.remove(entity);
            return;
        }
        Vec3 currentPosition = support.pose().position();
        if (previous != null
                && previous.blockPos().equals(support.blockPos())
                && previous.partName().equals(support.partName())) {
            Vec3 delta = currentPosition.subtract(previous.position());
            if (delta.lengthSqr() > 1.0E-9d) {
                entity.move(MoverType.PISTON, delta);
            }
        }
        RIDERS.put(entity, new RiderState(support.blockPos(), support.partName(), currentPosition));
    }

    private static boolean carries(Level level, Part part, Entity entity) {
        BlockState state = level.getBlockState(part.blockPos());
        return state.getBlock() instanceof ChaosRetainedBlock block && block.carriesEntity(state, part.partName(),
                entity);
    }

    private static Optional<Part> resolvePart(Level level, BlockPos pos, String partName) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChaosRetainedBlock retained) || !retained.hasAnimatedCollision(state)) {
            return Optional.empty();
        }
        for (Part part : resolve(level, pos, state, retained)) {
            if (part.partName().equals(partName)) {
                return Optional.of(part);
            }
        }
        return Optional.empty();
    }

    private static Part findSupportingPart(Level level, AABB entityBox) {
        AABB searchBox = entityBox.inflate(ChaosRetainedCollisionSettings.get().supportTolerance());
        Part best = null;
        double bestGap = Double.MAX_VALUE;
        for (Part part : collectParts(level, searchBox)) {
            AABB collisionBox = part.enclosingBox();
            double gap = entityBox.minY - collisionBox.maxY;
            if (gap < -ChaosRetainedCollisionSettings.get().supportTolerance()
                    || gap > ChaosRetainedCollisionSettings.get().supportTolerance()) {
                continue;
            }
            if (!GeoMultipartCollisionSolver.hasSupportFootprint(entityBox, collisionBox)) {
                continue;
            }
            double absGap = Math.abs(gap);
            if (absGap < bestGap) {
                bestGap = absGap;
                best = part;
            }
        }
        return best;
    }

    public static boolean isOccupied(Level level, AABB box) {
        Vec3 center = box.getCenter();
        Vec3 half = new Vec3(
                (box.maxX - box.minX) * 0.5d,
                (box.maxY - box.minY) * 0.5d,
                (box.maxZ - box.minZ) * 0.5d);
        for (Part part : collectParts(level, box)) {
            if (GeoMultipartHitboxMath.intersectsAabbAndOrientedBox(
                    part.pose(),
                    part.width() + ChaosRetainedCollisionSettings.get().seamMargin() * 2.0d,
                    part.height() + ChaosRetainedCollisionSettings.get().seamMargin() * 2.0d,
                    part.depth() + ChaosRetainedCollisionSettings.get().seamMargin() * 2.0d,
                    center, half.x, half.y, half.z)) {
                return true;
            }
        }
        return false;
    }

    public static Optional<AnimatedPartHit> animatedPartAt(Level level, BlockPos pos, Vec3 point, double tolerance) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChaosRetainedBlock retained)) {
            return Optional.empty();
        }
        AnimatedPartHit best = null;
        double bestOutside = tolerance;
        for (Part part : resolve(level, pos, state, retained)) {
            Vector3f local = new Vector3f(
                    (float) (point.x - part.pose().x()),
                    (float) (point.y - part.pose().y()),
                    (float) (point.z - part.pose().z()));
            part.pose().rotation().conjugate().transform(local);
            double halfX = part.width() * 0.5d;
            double halfY = part.height() * 0.5d;
            double halfZ = part.depth() * 0.5d;
            double outside = Math.max(Math.max(
                    Math.abs(local.x) - halfX, Math.abs(local.y) - halfY), Math.abs(local.z) - halfZ);
            if (outside > bestOutside) {
                continue;
            }
            bestOutside = outside;
            best = new AnimatedPartHit(part.partName(), localFace(local, halfX, halfY, halfZ));
        }
        return Optional.ofNullable(best);
    }

    private static Direction localFace(Vector3f local, double halfX, double halfY, double halfZ) {
        double x = Math.abs(local.x) / Math.max(halfX, 1.0E-6d);
        double y = Math.abs(local.y) / Math.max(halfY, 1.0E-6d);
        double z = Math.abs(local.z) / Math.max(halfZ, 1.0E-6d);
        if (x >= y && x >= z) {
            return local.x >= 0.0f ? Direction.EAST : Direction.WEST;
        }
        if (y >= z) {
            return local.y >= 0.0f ? Direction.UP : Direction.DOWN;
        }
        return local.z >= 0.0f ? Direction.SOUTH : Direction.NORTH;
    }

    public record AnimatedPartHit(String partName, Direction localFace) {
    }

    private static List<Part> resolve(Level level, BlockPos pos, BlockState state, ChaosRetainedBlock block) {
        ChaosRetainedAppearance appearance = block.getAppearance(state);
        if (appearance == null) {
            return List.of();
        }
        ResourceManager resources = level.getServer() != null
                ? level.getServer().getResourceManager()
                : null;
        ModelEntry entry;
        synchronized (MODELS) {
            entry = MODELS.computeIfAbsent(appearance.model(), id -> loadModel(id, resources));
        }
        BakedGeoModel model = entry.model();
        synchronized (model) {
            model.resetPose();
            applyAnimation(level, pos, state, block, appearance, model, resources);
            ArrayList<Part> parts = new ArrayList<>();
            Matrix4f identity = new Matrix4f();
            for (GeoBone root : model.topLevelBones()) {
                collect(root, identity, level, pos, state, block, entry.localBounds(), parts);
            }
            model.resetPose();
            return List.copyOf(parts);
        }
    }

    private static void applyAnimation(
            Level level, BlockPos pos, BlockState state, ChaosRetainedBlock block,
            ChaosRetainedAppearance appearance, BakedGeoModel model, ResourceManager resources) {
        if (appearance.animation() == null || appearance.clip() == null) {
            return;
        }
        GeoAnimationData animation = resources == null
                ? GeoAnimationLoader.load(appearance.animation())
                : GeoAnimationLoader.load(appearance.animation(), resources);
        GeoAnimationData.AnimationClip clip = animation.get(appearance.clip());
        if (clip == null) {
            return;
        }
        float cycle = animationCycle(level, pos, state, block, appearance);
        GeoAnimationRuntime.applyClipPose(animation, appearance.clip(), clip.lengthSeconds() * cycle, model::getBone);
    }

    private static float animationCycle(
            Level level, BlockPos pos, BlockState state, ChaosRetainedBlock block,
            ChaosRetainedAppearance appearance) {
        long tick = ChaosTicks.of(level);
        if (!appearance.triggered()) {
            float phase = appearance.phaseByPosition() ? phase(pos) : 0.0f;
            float cycle = tick * 0.05f * appearance.animationSpeed() + phase;
            return cycle - (float) Math.floor(cycle);
        }
        float target = Math.max(0.0f, Math.min(1.0f, block.getAnimationCycle(level, pos, state)));
        Long2ObjectOpenHashMap<AnimationState> states;
        synchronized (ANIMATIONS) {
            states = ANIMATIONS.computeIfAbsent(level, ignored -> new Long2ObjectOpenHashMap<>());
        }
        long key = pos.asLong();
        AnimationState animation;
        synchronized (states) {
            if ((tick & 255L) == 0L) {
                states.values().removeIf(entry ->
                        tick - entry.tick > IDLE_ANIMATION_EVICT_TICKS && entry.cycle == entry.target);
            }
            animation = states.get(key);
            if (animation == null) {
                states.put(key, new AnimationState(target, target, tick));
                return target;
            }
        }
        animation.advance(tick, appearance.animationSpeed());
        animation.target = target;
        return animation.cycle;
    }

    private static float phase(BlockPos pos) {
        int hash = pos.getX() * 73428767 ^ pos.getY() * 912931 ^ pos.getZ() * 42317861;
        return (hash & 0xFFFF) / 65536.0f;
    }

    private static void collect(
            GeoBone bone, Matrix4f parent, Level level, BlockPos pos, BlockState state, ChaosRetainedBlock block,
            Map<String, LocalBounds> bounds, List<Part> result) {
        Matrix4f matrix = new Matrix4f(parent)
                .translate(-bone.getPosX() / 16.0f, bone.getPosY() / 16.0f, bone.getPosZ() / 16.0f)
                .translate(bone.getPivotX() / 16.0f, bone.getPivotY() / 16.0f, bone.getPivotZ() / 16.0f)
                .rotateZ(bone.getRotZ()).rotateY(bone.getRotY()).rotateX(bone.getRotX())
                .scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ())
                .translate(-bone.getPivotX() / 16.0f, -bone.getPivotY() / 16.0f, -bone.getPivotZ() / 16.0f);
        LocalBounds local = bounds.get(bone.getName());
        if (local != null && block.usesAnimatedInteractionPose(state, bone.getName())) {
            Vector3f center = matrix.transformPosition(local.centerX(), local.centerY(), local.centerZ(),
                    new Vector3f());
            Vector3f matrixScale = matrix.getScale(new Vector3f());
            float scale = block.getScale(level, pos, state);
            float angle = (float) Math.toRadians(block.getYawDegrees(level, pos, state));
            float sin = (float) Math.sin(angle);
            float cos = (float) Math.cos(angle);
            Vec3 worldCenter = new Vec3(
                    pos.getX() + block.getOffsetX(level, pos, state) + (cos * center.x + sin * center.z) * scale,
                    pos.getY() + block.getOffsetY(level, pos, state) + center.y * scale,
                    pos.getZ() + block.getOffsetZ(level, pos, state) + (-sin * center.x + cos * center.z) * scale);
            Quaternionf rotation = new Quaternionf().rotationY(angle)
                    .mul(matrix.getNormalizedRotation(new Quaternionf())).normalize();
            GeoTrackedBonePose pose = new GeoTrackedBonePose(worldCenter, rotation);
            double width = local.width() * Math.abs(matrixScale.x) * scale;
            double height = local.height() * Math.abs(matrixScale.y) * scale;
            double depth = local.depth() * Math.abs(matrixScale.z) * scale;
            result.add(new Part(pos, bone.getName(), pose, width, height, depth, pose.computeEnclosingBox(width, height,
                    depth)));
        }
        for (GeoBone child : bone.getChildBones()) {
            collect(child, matrix, level, pos, state, block, bounds, result);
        }
    }

    private static ModelEntry loadModel(ResourceLocation resource, ResourceManager resources) {
        BakedGeoModel model = resources == null
                ? GeoModelLoader.load(resource)
                : GeoModelLoader.load(resource, resources);
        Map<String, LocalBounds> bounds = new HashMap<>();
        for (GeoBone root : model.topLevelBones()) {
            collectBounds(root, bounds);
        }
        return new ModelEntry(model, Map.copyOf(bounds));
    }

    private static void collectBounds(GeoBone bone, Map<String, LocalBounds> bounds) {
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        for (GeoCube cube : bone.getCubes()) {
            for (GeoQuad quad : cube.quads()) {
                for (GeoVertex vertex : quad.vertices()) {
                    minX = Math.min(minX, vertex.x()); minY = Math.min(minY, vertex.y()); minZ = Math.min(minZ,
                            vertex.z());
                    maxX = Math.max(maxX, vertex.x()); maxY = Math.max(maxY, vertex.y()); maxZ = Math.max(maxZ,
                            vertex.z());
                }
            }
        }
        if (minX <= maxX) {
            bounds.put(bone.getName(), new LocalBounds(minX, minY, minZ, maxX, maxY, maxZ));
        }
        for (GeoBone child : bone.getChildBones()) {
            collectBounds(child, bounds);
        }
    }

    public record Part(
            BlockPos blockPos, String partName, GeoTrackedBonePose pose,
            double width, double height, double depth, AABB enclosingBox) {
    }

    private record RiderState(BlockPos blockPos, String partName, Vec3 position) {
    }

    private record ModelEntry(BakedGeoModel model, Map<String, LocalBounds> localBounds) {
    }

    private record LocalBounds(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        float centerX() { return (this.minX + this.maxX) * 0.5f; }
        float centerY() { return (this.minY + this.maxY) * 0.5f; }
        float centerZ() { return (this.minZ + this.maxZ) * 0.5f; }
        float width() { return this.maxX - this.minX; }
        float height() { return this.maxY - this.minY; }
        float depth() { return this.maxZ - this.minZ; }
    }

    private static final class AnimationState {
        private float cycle;
        private float target;
        private long tick;

        private AnimationState(float cycle, float target, long tick) {
            this.cycle = cycle;
            this.target = target;
            this.tick = tick;
        }

        private void advance(long currentTick, float speed) {
            long elapsed = Math.max(0L, currentTick - this.tick);
            float step = elapsed * 0.05f * speed;
            if (this.cycle < this.target) {
                this.cycle = Math.min(this.target, this.cycle + step);
            } else if (this.cycle > this.target) {
                this.cycle = Math.max(this.target, this.cycle - step);
            }
            this.tick = currentTick;
        }
    }
}
