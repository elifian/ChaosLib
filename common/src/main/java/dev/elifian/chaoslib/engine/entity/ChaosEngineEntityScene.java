package dev.elifian.chaoslib.engine.entity;

import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.engine.ChaosEngineInstanceStorage;
import dev.elifian.chaoslib.engine.ChaosEngineRetainedScene;
import dev.elifian.chaoslib.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.platform.ClientOnly;

/**
 * The retained ChaosEngine entity scene: {@link ChaosRetainedEntity} instances live in a persistent
 * {@link ChaosEngineEntityTable} slot, written once at spawn and touched again only on the client tick
 * that actually moves the entity. Everything shared with the block scene - GPU visibility, the indirect
 * draw loop, pose baking - is inherited from {@link ChaosEngineRetainedScene}.
 *
 * <p>Entities have no Iris shader-pack fast path: unlike blocks, they are not chunk-section-local data a
 * pack already expects to sample from a texture buffer, so {@link ChaosEngineRetainedScene#tryDrawShaderPack}
 * always returns {@code false} here. While a shader pack is active {@link ChaosEngine} skips this scene's
 * draw and {@link ChaosRetainedEntityDispatcher} draws each entity through the pack's own passes instead;
 * the records keep ticking so switching packs off needs no re-admission.
 */
@ClientOnly
public final class ChaosEngineEntityScene extends ChaosEngineRetainedScene {
    private static final String CULL_SHADER = "assets/chaoslib/shaders/internal/engine/entity_cull.comp";
    private static final String DRAW_VERTEX_SHADER = "assets/chaoslib/shaders/internal/engine/entity_draw.vsh";
    private static final String DRAW_FRAGMENT_SHADER = "assets/chaoslib/shaders/internal/engine/draw.fsh";
    private static final int INITIAL_ARENA_VERTICES = 65536;
    private static final int INITIAL_POSE_BANK_CAPACITY = 4096;

    private final ChaosEngineEntityTable instances;

    public ChaosEngineEntityScene(int initialInstanceCapacity) {
        super(initialInstanceCapacity, INITIAL_ARENA_VERTICES, INITIAL_POSE_BANK_CAPACITY,
                CULL_SHADER, DRAW_VERTEX_SHADER, DRAW_FRAGMENT_SHADER);
        this.instances = new ChaosEngineEntityTable(initialInstanceCapacity);
    }

    @Override
    protected ChaosEngineInstanceStorage storage() {
        return this.instances;
    }

    /** Adds a persistent instance and seeds both interpolation endpoints with the same position/yaw/pitch. */
    public int addInstance(
            int drawSlot,
            int blockX,
            int blockY,
            int blockZ,
            float offsetX,
            float offsetY,
            float offsetZ,
            float yaw,
            float pitch,
            float phaseSeconds,
            float animationSpeed,
            int tint,
            int packedLight
    ) {
        DrawSlotInfo info = drawSlotInfo(drawSlot);
        int instanceSlot = this.instances.allocate();
        this.instances.write(
                instanceSlot,
                blockX,
                blockY,
                blockZ,
                offsetX,
                offsetY,
                offsetZ,
                yaw,
                pitch,
                drawSlot,
                info.poseBase(),
                info.bucketCount(),
                info.boneCount(),
                tint,
                packedLight,
                phaseSeconds,
                animationSpeed,
                info.boundingRadius());

        onInstanceAdded(drawSlot);
        return instanceSlot;
    }

    /** Advances one client tick while retaining the previous position/yaw/pitch for shader interpolation. */
    public void tick(
            int instanceSlot,
            int blockX,
            int blockY,
            int blockZ,
            float offsetX,
            float offsetY,
            float offsetZ,
            float yaw,
            float pitch
    ) {
        this.instances.tick(instanceSlot, blockX, blockY, blockZ, offsetX, offsetY, offsetZ, yaw, pitch);
    }

    /** See {@link ChaosEngineEntityTable#interpolatedPitch}. */
    public float interpolatedPitch(int instanceSlot, float partialTick) {
        return this.instances.interpolatedPitch(instanceSlot, partialTick);
    }

    /** Updates hurt/death effects; see {@link ChaosEngineEntityTable#writeEffects}. */
    public void updateInstanceEffects(
            int instanceSlot, int damageTint, float deathRoll, float deathStartSeconds, float transparency) {
        this.instances.writeEffects(instanceSlot, damageTint, deathRoll, deathStartSeconds, transparency);
    }

    /** Updates the {@code ChaosShaderEffect} parameters of a live instance. */
    public void updateInstanceEffectParams(int instanceSlot, float x, float y, float z, float w) {
        this.instances.writeEffectParams(instanceSlot, x, y, z, w);
    }

    /**
     * Re-anchors an already-registered instance's GPU animation clock without touching position/light. See
     * {@link ChaosEngineEntityTable#writeAnimationPhase}.
     */
    public void updateInstancePhase(int instanceSlot, float phaseSeconds, float animationSpeed) {
        this.instances.writeAnimationPhase(instanceSlot, phaseSeconds, animationSpeed);
    }

    /**
     * Reserves a single-bucket pose-bank slot sized for {@code model}'s bone count, owned exclusively by
     * one instance for the duration of a clip cross-fade. See
     * {@link dev.elifian.chaoslib.engine.ChaosEnginePoseBank#acquireTransientSlot}.
     */
    public int acquireTransientPoseSlot(BakedGeoModel model) {
        return poseBank().acquireTransientSlot(ChaosGpuGeoMesh.getOrCreate(model));
    }

    /** Bone count of {@code model}'s mesh, for sizing or repointing a transient blend slot. */
    public int transientPoseBoneCount(BakedGeoModel model) {
        return ChaosGpuGeoMesh.getOrCreate(model).getIndexedBones().size();
    }

    /**
     * Bakes {@code model}'s current bone pose - already mutated by the caller for this tick's blend
     * weight - into the transient slot at {@code base}.
     */
    public void writeTransientPose(int base, BakedGeoModel model) {
        poseBank().writeTransientPose(base, ChaosGpuGeoMesh.getOrCreate(model), model);
    }

    /** Returns a transient blend slot to the pool once its instance's cross-fade finishes. */
    public void releaseTransientPoseSlot(int base, BakedGeoModel model) {
        poseBank().releaseTransientSlot(base, ChaosGpuGeoMesh.getOrCreate(model).getIndexedBones().size());
    }

    /**
     * Repoints a live instance's pose-bank pointer without touching position, light or animation clock -
     * used to move a transitioning instance into its transient blend slot and back out to the permanent
     * pose bank once the cross-fade finishes. See {@link ChaosEngineEntityTable#writePoseSlot}.
     */
    public void updateInstancePose(int instanceSlot, int poseBase, int bucketCount, int boneCount) {
        this.instances.writePoseSlot(instanceSlot, poseBase, bucketCount, boneCount);
    }

    /** Points a live instance back at its draw slot's baked pose buckets, ending a cross-fade. */
    public void restoreInstancePose(int instanceSlot, int drawSlot) {
        DrawSlotInfo info = drawSlotInfo(drawSlot);
        this.instances.writePoseSlot(instanceSlot, info.poseBase(), info.bucketCount(), info.boneCount());
    }
}
