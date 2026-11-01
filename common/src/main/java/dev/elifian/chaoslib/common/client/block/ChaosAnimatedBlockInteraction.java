package dev.elifian.chaoslib.common.client.block;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedCollisionSettings;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.api.render.ChaosRenderSpaces;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.cache.object.GeoCube;
import dev.elifian.chaoslib.common.cache.object.GeoQuad;
import dev.elifian.chaoslib.common.cache.object.GeoVertex;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.block.ChaosAnimatedCollisionBlocks;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedPlacement;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedWorldIndex;
import dev.elifian.chaoslib.common.loading.GeoModelLoader;
import dev.elifian.chaoslib.common.multipart.collision.GeoMultipartCollisionSolver;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartHitboxMath;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.util.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@ClientOnly
public final class ChaosAnimatedBlockInteraction {
    private static Player lastCarriedPlayer;
    private static BlockPos lastSupportPos;
    private static String lastSupportPart;
    private static Vec3 lastSupportPosition;

    public static void carryLocalPlayer(Player player) {
        Level level = player.level();
        if (!level.isClientSide()) return;
        if (player != lastCarriedPlayer) {
            lastCarriedPlayer = player;
            lastSupportPos = null;
            lastSupportPart = null;
            lastSupportPosition = null;
        }

        SupportedPart support = null;
        if (lastSupportPos != null) {
            support = resolvePart(level, lastSupportPos, lastSupportPart).filter(part -> GeoMultipartCollisionSolver.hasSupportFootprint(player.getBoundingBox(), part.pose().computeEnclosingBox(part.width(), part.height(), part.depth()))).map(part -> new SupportedPart(lastSupportPos, part.part(), part.pose().position())).orElse(null);
        }
        if (support == null) support = findSupport(level, player.getBoundingBox());
        if (support == null || player.isPassenger() || player.isSpectator() || !(level.getBlockState(support.blockPos()).getBlock() instanceof ChaosRetainedBlock supportBlock) || !supportBlock.carriesEntity(level.getBlockState(support.blockPos()), support.partName(), player)) {
            lastSupportPos = null;
            lastSupportPart = null;
            lastSupportPosition = null;
            return;
        }

        if (lastSupportPos != null && lastSupportPos.equals(support.blockPos()) && lastSupportPart.equals(support.partName())) {
            Vec3 delta = support.position().subtract(lastSupportPosition);
            if (delta.lengthSqr() > 1.0E-9d) {
                player.setPos(player.getX() + delta.x, player.getY() + delta.y, player.getZ() + delta.z);
            }
        }
        lastSupportPos = support.blockPos();
        lastSupportPart = support.partName();
        lastSupportPosition = support.position();
    }

    private static Optional<AnimatedPart> resolvePart(Level level, BlockPos pos, String partName) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChaosRetainedBlock block) || !block.hasAnimatedCollision(state)) {
            return Optional.empty();
        }
        return Optional.ofNullable(resolve(pos, state, block).get(partName));
    }

    private static SupportedPart findSupport(Level level, AABB entityBox) {
        double tolerance = ChaosRetainedCollisionSettings.get().supportTolerance();
        AABB gapBox = entityBox.inflate(tolerance);
        SupportedPart[] best = {null};
        double[] bestGap = {Double.MAX_VALUE};
        ChaosAnimatedCollisionBlocks.forEachNear(level, entityBox, (pos, state, block) -> {
            for (AnimatedPart part : resolve(pos, state, block).values()) {
                AABB box = part.pose().computeEnclosingBox(part.width(), part.height(), part.depth());
                double gap = Math.abs(entityBox.minY - box.maxY);
                boolean supports = box.intersects(gapBox) && gap <= tolerance && gap < bestGap[0] && GeoMultipartCollisionSolver.hasSupportFootprint(entityBox, box);
                if (!supports) continue;
                bestGap[0] = gap;
                best[0] = new SupportedPart(pos, part.part(), part.pose().position());
            }
        });
        return best[0];
    }

    private static final Map<ResourceLocation, ModelEntry> MODELS = new HashMap<>();

    private ChaosAnimatedBlockInteraction() {
    }

    public static void invalidateCaches() {
        synchronized (MODELS) {
            MODELS.clear();
        }
        lastCarriedPlayer = null;
        lastSupportPos = null;
        lastSupportPart = null;
        lastSupportPosition = null;
    }

    public static Map<String, AnimatedPart> resolve(BlockPos pos, BlockState state, ChaosRetainedBlock block) {
        ChaosRetainedAppearance appearance = block.getAppearance(state);
        if (appearance == null) return Map.of();

        ModelEntry entry = modelEntry(appearance);
        entry.model().resetPose();
        applyAnimation(entry.model(), pos, appearance);
        Map<String, Matrix4f> bones = poseBones(entry.model(), state, block);
        entry.model().resetPose();

        Matrix4d placement = ChaosRetainedPlacement.modelToBlock(block, Minecraft.getInstance().level, pos, state, appearance);
        Map<String, AnimatedPart> resolved = new LinkedHashMap<>();
        bones.forEach((name, bone) -> {
            LocalBounds local = entry.localBounds().get(name);
            if (local != null) resolved.put(name, animatedPart(name, bone, local, pos, placement));
        });
        return Map.copyOf(resolved);
    }

    /** Per animated-pose bone, the block-local matrix from its rest-pose geometry to its current pose. */
    public static Map<String, Matrix4f> boneDeltas(BlockPos pos, BlockState state, ChaosRetainedBlock block) {
        ChaosRetainedAppearance appearance = block.getAppearance(state);
        if (appearance == null) return Map.of();

        BakedGeoModel model = modelEntry(appearance).model();
        model.resetPose();
        Map<String, Matrix4f> rest = poseBones(model, state, block);
        Map<String, Matrix4f> posed = applyAnimation(model, pos, appearance) ? poseBones(model, state, block) : Map.of();
        model.resetPose();

        Matrix4d placement = ChaosRetainedPlacement.modelToBlock(block, Minecraft.getInstance().level, pos, state, appearance);
        Matrix4d inversePlacement = new Matrix4d(placement).invert();
        Map<String, Matrix4f> deltas = new LinkedHashMap<>();
        posed.forEach((name, bone) -> {
            Matrix4d delta = new Matrix4d(placement).mul(new Matrix4d(bone)).mul(new Matrix4d(rest.get(name)).invert()).mul(inversePlacement);
            deltas.put(name, new Matrix4f().set(delta));
        });
        return deltas;
    }

    private static ModelEntry modelEntry(ChaosRetainedAppearance appearance) {
        synchronized (MODELS) {
            return MODELS.computeIfAbsent(appearance.model(), ChaosAnimatedBlockInteraction::loadModel);
        }
    }

    private static boolean applyAnimation(BakedGeoModel model, BlockPos pos, ChaosRetainedAppearance appearance) {
        if (appearance.animation() == null || appearance.clip() == null) return false;
        GeoAnimationData animation = GeoAnimationLoader.load(appearance.animation());
        GeoAnimationData.AnimationClip clip = animation.get(appearance.clip());
        if (clip == null) return false;
        ChaosRetainedWorldIndex index = ChaosEngine.getRetainedIndex();
        float cycle = index == null ? 0.0f : index.animationCycle(pos);
        GeoAnimationRuntime.applyClipPose(animation, appearance.clip(), clip.lengthSeconds() * cycle, model.boneIndex()::get);
        return true;
    }

    private static Map<String, Matrix4f> poseBones(BakedGeoModel model, BlockState state, ChaosRetainedBlock block) {
        Map<String, Matrix4f> bones = new LinkedHashMap<>();
        PoseStack poseStack = new PoseStack();
        for (GeoBone root : model.topLevelBones()) collect(root, poseStack, state, block, bones);
        return bones;
    }

    public static Optional<AnimatedHit> raycast(BlockPos pos, BlockState state, ChaosRetainedBlock block, Vec3 from, Vec3 to) {
        AnimatedHit nearest = null;
        for (AnimatedPart part : resolve(pos, state, block).values()) {
            Optional<Vec3> location = GeoMultipartHitboxMath.raycast(part.pose(), part.width(), part.height(), part.depth(), from, to);
            if (location.isEmpty()) continue;
            double distance = from.distanceToSqr(location.get());
            if (nearest == null || distance < nearest.distanceSquared()) {
                nearest = new AnimatedHit(part.part(), part, location.get(), distance);
            }
        }
        return Optional.ofNullable(nearest);
    }


    public static void clear() {
        MODELS.clear();
    }

    private static ModelEntry loadModel(ResourceLocation resource) {
        BakedGeoModel model = GeoModelLoader.load(resource);
        Map<String, LocalBounds> bounds = new HashMap<>();
        for (GeoBone root : model.topLevelBones()) collectBounds(root, bounds);
        return new ModelEntry(model, Map.copyOf(bounds));
    }

    private static void collect(GeoBone bone, PoseStack stack, BlockState state, ChaosRetainedBlock block, Map<String, Matrix4f> bones) {
        stack.pushPose();
        RenderUtils.prepMatrixForBone(stack, bone);
        if (block.usesAnimatedInteractionPose(state, bone.getName())) bones.put(bone.getName(), new Matrix4f(stack.last().pose()));
        for (GeoBone child : bone.getChildBones()) collect(child, stack, state, block, bones);
        stack.popPose();
    }

    private static AnimatedPart animatedPart(String name, Matrix4f bone, LocalBounds local, BlockPos pos, Matrix4d placement) {
        Matrix4d boneToBlock = new Matrix4d(placement).mul(new Matrix4d(bone));
        Vector3d center = boneToBlock.transformPosition(local.centerX(), local.centerY(), local.centerZ(), new Vector3d());
        Vector3d scale = boneToBlock.getScale(new Vector3d());
        Vec3 worldCenter = new Vec3(pos.getX() + center.x, pos.getY() + center.y, pos.getZ() + center.z);
        Quaternionf rotation = new Quaternionf().set(boneToBlock.getNormalizedRotation(new Quaterniond()));
        return new AnimatedPart(name, new GeoTrackedBonePose(worldCenter, rotation), local.width() * scale.x, local.height() * scale.y, local.depth() * scale.z);
    }

    private static void collectBounds(GeoBone bone, Map<String, LocalBounds> bounds) {
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        float maxZ = Float.NEGATIVE_INFINITY;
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
        if (minX <= maxX) bounds.put(bone.getName(), new LocalBounds(minX, minY, minZ, maxX, maxY, maxZ));
        for (GeoBone child : bone.getChildBones()) collectBounds(child, bounds);
    }

    public record AnimatedPart(String part, GeoTrackedBonePose pose, double width, double height, double depth) {
    }
    private record SupportedPart(BlockPos blockPos, String partName, Vec3 position) {
    }
    public record AnimatedHit(String part, AnimatedPart animatedPart, Vec3 location, double distanceSquared) {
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

    public static void pickAnimatedRetainedPart(Minecraft minecraft, float partialTicks) {
        Entity camera = minecraft.getCameraEntity();
        if (minecraft.level == null || camera == null || minecraft.hitResult == null) return;
        Vec3 from = camera.getEyePosition(partialTicks);
        Vec3 hitLocation = minecraft.hitResult.getLocation();
        Matrix4d storageToWorld = minecraft.hitResult instanceof BlockHitResult blockHit ? ChaosRenderSpaces.storageToWorld(minecraft.level, blockHit.getBlockPos().getX(), blockHit.getBlockPos().getY(), blockHit.getBlockPos().getZ(), partialTicks) : null;
        if (storageToWorld != null) hitLocation = transform(storageToWorld, hitLocation);
        double reach = Math.min(from.distanceTo(hitLocation), pickRange(minecraft));
        Vec3 to = from.add(camera.getViewVector(partialTicks).scale(reach));
        if (storageToWorld != null) {
            Matrix4d worldToStorage = storageToWorld.invert();
            from = transform(worldToStorage, from);
            to = transform(worldToStorage, to);
        }
        double nearestDistance = reach * reach;
        ChaosAnimatedBlockInteraction.AnimatedHit nearest = null;
        BlockPos nearestPos = null;

        int minX = (int) Math.floor(Math.min(from.x, to.x)) - 1;
        int minY = (int) Math.floor(Math.min(from.y, to.y)) - 1;
        int minZ = (int) Math.floor(Math.min(from.z, to.z)) - 1;
        int maxX = (int) Math.floor(Math.max(from.x, to.x)) + 1;
        int maxY = (int) Math.floor(Math.max(from.y, to.y)) + 1;
        int maxZ = (int) Math.floor(Math.max(from.z, to.z)) + 1;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                LevelChunk chunk = minecraft.level.getChunk(x >> 4, z >> 4);
                for (int y = minY; y <= maxY; y++) {
                    cursor.set(x, y, z);
                    BlockState state = chunk.getBlockState(cursor);
                    if (!(state.getBlock() instanceof ChaosRetainedBlock block)) continue;
                    ChaosAnimatedBlockInteraction.AnimatedHit hit = ChaosAnimatedBlockInteraction.raycast(cursor.immutable(), state, block, from, to).orElse(null);
                    if (hit != null && hit.distanceSquared() < nearestDistance) {
                        nearestDistance = hit.distanceSquared();
                        nearest = hit;
                        nearestPos = cursor.immutable();
                    }
                }
            }
        }
        if (nearest == null) return;
        Vec3 direction = from.subtract(nearest.location());
//#if MC >= 26.3
        //$$ Direction face = Direction.getApproximateNearest((float) direction.x, (float) direction.y, (float) direction.z);
//#else
        Direction face = Direction.getNearest((float) direction.x, (float) direction.y, (float) direction.z);
//#endif
        minecraft.hitResult = new BlockHitResult(nearest.location(), face, nearestPos, false);
    }

    private static Vec3 transform(Matrix4d matrix, Vec3 position) {
        Vector3d transformed = matrix.transformPosition(new Vector3d(position.x, position.y, position.z));
        return new Vec3(transformed.x, transformed.y, transformed.z);
    }

//#if MC >= 1.21.1
    //$$ private static double pickRange(Minecraft minecraft) {
        //$$ if (minecraft.player == null) return 0.0;
        //$$ return Math.max(minecraft.player.blockInteractionRange(), minecraft.player.entityInteractionRange());
    //$$ }
//#else
    private static double pickRange(Minecraft minecraft) {
        return minecraft.gameMode == null ? 0.0 : minecraft.gameMode.getPickRange();
    }
//#endif
}
