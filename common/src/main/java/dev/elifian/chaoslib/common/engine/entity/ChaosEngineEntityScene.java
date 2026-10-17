package dev.elifian.chaoslib.common.engine.entity;

import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.engine.ChaosEngineInstanceStorage;
import dev.elifian.chaoslib.common.engine.ChaosEngineSectionVisibility;
import dev.elifian.chaoslib.common.engine.ChaosEngineRetainedScene;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.jetbrains.annotations.Nullable;

@ClientOnly
public final class ChaosEngineEntityScene extends ChaosEngineRetainedScene {
    private static final String CULL_SHADER = "assets/chaoslib/shaders/internal/engine/entity_cull.comp";
    private static final String DRAW_VERTEX_SHADER = "assets/chaoslib/shaders/internal/engine/entity_draw.vsh";
    private static final String DRAW_FRAGMENT_SHADER = "assets/chaoslib/shaders/internal/engine/draw.fsh";
    private static final int INITIAL_ARENA_VERTICES = 65536;
    private static final int INITIAL_POSE_BANK_CAPACITY = 4096;

    private final ChaosEngineEntityTable instances;

    public ChaosEngineEntityScene(int initialInstanceCapacity) {
        super(initialInstanceCapacity, INITIAL_ARENA_VERTICES, INITIAL_POSE_BANK_CAPACITY, CULL_SHADER, DRAW_VERTEX_SHADER, DRAW_FRAGMENT_SHADER);
        this.instances = new ChaosEngineEntityTable(initialInstanceCapacity);
    }

    @Override
    protected ChaosEngineInstanceStorage storage() {
        return this.instances;
    }

    @Override
    protected void markOccupiedSections(ChaosEngineSectionVisibility visibility) {
        ChaosRetainedEntityManager.markOccupiedSections(visibility);
    }

    @Override
    protected boolean usesEntityRecords() {
        return true;
    }

    @Override
    protected boolean drawsInShaderPack(@Nullable ChaosShaderEffect effect) {
        return drawsEffectInShaderPack(effect);
    }

    static boolean drawsEffectInShaderPack(@Nullable ChaosShaderEffect effect) {
        return effect == null || effect.vertexSource() == null;
    }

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

    public void updateTickPhase(int instanceSlot, float tickPhase) {
        this.instances.writeTickPhase(instanceSlot, tickPhase);
    }

    public float interpolatedPitch(int instanceSlot, float partialTick) {
        return this.instances.interpolatedPitch(instanceSlot, partialTick);
    }

    public void updateInstanceEffects(int instanceSlot, int damageTint, float deathRoll, float deathStartSeconds, float transparency) {
        this.instances.writeEffects(instanceSlot, damageTint, deathRoll, deathStartSeconds, transparency);
    }

    public void updateInstanceEffectParams(int instanceSlot, float x, float y, float z, float w) {
        this.instances.writeEffectParams(instanceSlot, x, y, z, w);
    }

    public void updateInstancePhase(int instanceSlot, float phaseSeconds, float animationSpeed) {
        this.instances.writeAnimationPhase(instanceSlot, phaseSeconds, animationSpeed);
    }

    public int acquireTransientPoseSlot(BakedGeoModel model) {
        return poseBank().acquireTransientSlot(ChaosGpuGeoMesh.getOrCreate(model));
    }

    public int transientPoseBoneCount(BakedGeoModel model) {
        return ChaosGpuGeoMesh.getOrCreate(model).getIndexedBones().size();
    }

    public void writeTransientPose(int base, BakedGeoModel model) {
        poseBank().writeTransientPose(base, ChaosGpuGeoMesh.getOrCreate(model), model);
    }

    public void releaseTransientPoseSlot(int base, BakedGeoModel model) {
        poseBank().releaseTransientSlot(base, ChaosGpuGeoMesh.getOrCreate(model).getIndexedBones().size());
    }

    public void updateInstancePose(int instanceSlot, int poseBase, int bucketCount, int boneCount) {
        this.instances.writePoseSlot(instanceSlot, poseBase, bucketCount, boneCount);
    }

    public void restoreInstancePose(int instanceSlot, int drawSlot) {
        DrawSlotInfo info = drawSlotInfo(drawSlot);
        this.instances.writePoseSlot(instanceSlot, info.poseBase(), info.bucketCount(), info.boneCount());
    }
}
