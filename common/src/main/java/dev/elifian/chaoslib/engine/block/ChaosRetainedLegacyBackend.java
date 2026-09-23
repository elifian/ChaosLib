package dev.elifian.chaoslib.engine.block;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuAnimationPoseStorage;
import dev.elifian.chaoslib.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.gpu.render.ChaosGpuPoseDataCache;
import dev.elifian.chaoslib.gpu.render.ChaosGpuRenderRuntime;
import dev.elifian.chaoslib.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.gpu.render.ChaosShaderRenderPhase;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Compatibility backend for hardware without compute shaders, SSBOs or indirect draws.
 *
 * <p>Positions remain section-retained and poses are shared across 64 time buckets. Visibility and transform
 * submission are necessarily linear on the CPU, after which the existing ChaosLib renderer chooses its
 * transform-feedback, texture-buffer or CPU implementation.
 */
@ClientOnly
public final class ChaosRetainedLegacyBackend implements ChaosRetainedRenderBackend {
    private static final int POSE_BUCKETS = 64;
    private static final int INITIAL_CAPACITY = 1024;

    private final List<DrawGroup> groups = new ArrayList<>();
    private final Map<DrawKey, Integer> groupByKey = new HashMap<>();
    private final FrustumIntersection frustum = new FrustumIntersection();
    private final Matrix4f combinedMatrix = new Matrix4f();
    private final Matrix4f poseMatrix = new Matrix4f();

    private int[] blockX = new int[INITIAL_CAPACITY];
    private int[] blockY = new int[INITIAL_CAPACITY];
    private int[] blockZ = new int[INITIAL_CAPACITY];
    private int[] drawSlot = new int[INITIAL_CAPACITY];
    private int[] tint = new int[INITIAL_CAPACITY];
    private int[] packedLight = new int[INITIAL_CAPACITY];
    private byte[] yawSteps = new byte[INITIAL_CAPACITY];
    private float[] offsetX = new float[INITIAL_CAPACITY];
    private float[] offsetY = new float[INITIAL_CAPACITY];
    private float[] offsetZ = new float[INITIAL_CAPACITY];
    private float[] phase = new float[INITIAL_CAPACITY];
    private float[] animationSpeed = new float[INITIAL_CAPACITY];
    private float[] triggerTime = new float[INITIAL_CAPACITY];
    private float[] startCycle = new float[INITIAL_CAPACITY];
    private boolean[] triggered = new boolean[INITIAL_CAPACITY];
    private boolean[] targetOpen = new boolean[INITIAL_CAPACITY];
    private int[] freeSlots = new int[256];
    private int freeCount;
    private int highWater;

    public ChaosRetainedLegacyBackend() {
        Arrays.fill(this.drawSlot, -1);
    }

    @Override
    public int registerDraw(
            BakedGeoModel model,
            @Nullable GeoAnimationData animationData,
            @Nullable String clipName,
            ResourceLocation texture,
            RenderType renderType,
            @Nullable ChaosShaderEffect effect,
            float boundingRadius
    ) {
        DrawKey key = new DrawKey(model, clipName, texture, renderType);
        Integer existing = this.groupByKey.get(key);
        if (existing != null) {
            return existing;
        }

        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(model);
        GeoAnimationData.AnimationClip clip = animationData == null || clipName == null
                ? null
                : animationData.get(clipName);
        int bucketCount = clip == null ? 1 : POSE_BUCKETS;
        float clipLength = clip == null ? 0.0f : Math.max(1.0e-3f, clip.lengthSeconds());
        float[][] rawPoses = new float[bucketCount][];
        PoseKey[] poseKeys = new PoseKey[bucketCount];

        try {
            for (int bucket = 0; bucket < bucketCount; bucket++) {
                model.resetPose();
                if (clip != null) {
                    float time = clipLength * bucket / bucketCount;
                    GeoAnimationRuntime.applyClipPose(animationData, clipName, time, model::getBone);
                }
                rawPoses[bucket] = ChaosGpuPoseDataCache.createBonePoseData(model, mesh);
                poseKeys[bucket] = new PoseKey(key, bucket);
            }
        } finally {
            model.resetPose();
        }

        int slot = this.groups.size();
        this.groups.add(new DrawGroup(
                mesh, texture, renderType, boundingRadius, rawPoses, poseKeys, new Object[bucketCount]));
        this.groupByKey.put(key, slot);
        return slot;
    }

    // This compatibility path draws with immediate-mode flat lighting only; faceLight and cullMask are
    // computed for the retained GL 4.3 backend's per-face lighting/occlusion and have no equivalent here.
    @Override
    public int addInstance(
            int drawSlot,
            int blockX,
            int blockY,
            int blockZ,
            float offsetX,
            float offsetY,
            float offsetZ,
            float phaseSeconds,
            float animationSpeed,
            int tint,
            int packedLight,
            int yawSteps,
            int[] faceLight,
            int cullMask,
            boolean triggered,
            float restingCycle
    ) {
        int slot = allocate();
        this.blockX[slot] = blockX;
        this.blockY[slot] = blockY;
        this.blockZ[slot] = blockZ;
        this.drawSlot[slot] = drawSlot;
        this.offsetX[slot] = offsetX;
        this.offsetY[slot] = offsetY;
        this.offsetZ[slot] = offsetZ;
        this.phase[slot] = phaseSeconds;
        this.animationSpeed[slot] = animationSpeed;
        this.tint[slot] = tint;
        this.packedLight[slot] = packedLight;
        this.yawSteps[slot] = (byte) (yawSteps & 3);
        this.triggered[slot] = triggered;
        this.targetOpen[slot] = restingCycle >= 0.5f;
        this.triggerTime[slot] = ChaosEngineConfig.currentAnimationSeconds();
        this.startCycle[slot] = restingCycle;
        return slot;
    }

    @Override
    public void retrigger(int instanceSlot, boolean targetOpen) {
        if (instanceSlot < 0 || instanceSlot >= this.highWater
                || this.drawSlot[instanceSlot] < 0 || !this.triggered[instanceSlot]) {
            return;
        }

        float now = ChaosEngineConfig.currentAnimationSeconds();
        float previousTarget = this.targetOpen[instanceSlot] ? 1.0f : 0.0f;
        this.startCycle[instanceSlot] = ChaosEngineBlockTable.interpolateTriggeredCycle(
                this.startCycle[instanceSlot], previousTarget, this.triggerTime[instanceSlot], now,
                this.animationSpeed[instanceSlot]);
        this.triggerTime[instanceSlot] = now;
        this.targetOpen[instanceSlot] = targetOpen;
    }

    @Override
    public void removeInstance(int drawSlot, int instanceSlot) {
        if (instanceSlot < 0 || instanceSlot >= this.highWater || this.drawSlot[instanceSlot] < 0) {
            return;
        }
        this.drawSlot[instanceSlot] = -1;
        if (this.freeCount == this.freeSlots.length) {
            this.freeSlots = Arrays.copyOf(this.freeSlots, this.freeSlots.length * 2);
        }
        this.freeSlots[this.freeCount++] = instanceSlot;
    }

    @Override
    public void clear() {
        Arrays.fill(this.drawSlot, 0, this.highWater, -1);
        this.groups.clear();
        this.groupByKey.clear();
        this.highWater = 0;
        this.freeCount = 0;
    }

    @Override
    public void render(ChaosWorldRenderContext context) {
        Camera camera = context.camera();
        if (camera == null || context.poseStack() == null || this.highWater == 0) {
            return;
        }

        Matrix4f localView = context.poseStack().last().pose();
        this.combinedMatrix
                .set(context.projectionMatrix())
                .mul(RenderSystem.getModelViewMatrix())
                .mul(localView);
        this.frustum.set(this.combinedMatrix);

        double cameraX = camera.getPosition().x;
        double cameraY = camera.getPosition().y;
        double cameraZ = camera.getPosition().z;
        float maxDistance = ChaosEngineConfig.getMaxRenderDistanceBlocks();
        float maxDistanceSquared = maxDistance * maxDistance;
        float animationTime = ChaosEngineConfig.currentAnimationSeconds();
        float[] previousColor = RenderSystem.getShaderColor().clone();

        for (DrawGroup group : this.groups) {
            for (int bucket = 0; bucket < group.rawPoses.length; bucket++) {
                Object uploaded = ChaosGpuAnimationPoseStorage.prepareUploadedPoseToken(
                        group.mesh,
                        group.rawPoses[bucket],
                        group.poseKeys[bucket],
                        group.poseKeys[bucket]);
                group.poseTokens[bucket] = uploaded == null ? group.rawPoses[bucket] : uploaded;
            }
        }

        for (int slot = 0; slot < this.highWater; slot++) {
            int groupIndex = this.drawSlot[slot];
            if (groupIndex < 0) {
                continue;
            }

            DrawGroup group = this.groups.get(groupIndex);
            float relativeX = (float) (this.blockX[slot] + this.offsetX[slot] - cameraX);
            float relativeY = (float) (this.blockY[slot] + this.offsetY[slot] - cameraY);
            float relativeZ = (float) (this.blockZ[slot] + this.offsetZ[slot] - cameraZ);
            float distanceSquared = relativeX * relativeX + relativeY * relativeY + relativeZ * relativeZ;
            if (distanceSquared > maxDistanceSquared
                    || !this.frustum.testSphere(relativeX, relativeY, relativeZ, group.boundingRadius)) {
                continue;
            }

            int packedTint = this.tint[slot];
            RenderSystem.setShaderColor(
                    ((packedTint >>> 24) & 0xFF) / 255.0f,
                    ((packedTint >>> 16) & 0xFF) / 255.0f,
                    ((packedTint >>> 8) & 0xFF) / 255.0f,
                    (packedTint & 0xFF) / 255.0f);

            float cycle;
            if (this.triggered[slot]) {
                float targetCycle = this.targetOpen[slot] ? 1.0f : 0.0f;
                cycle = ChaosEngineBlockTable.interpolateTriggeredCycle(
                        this.startCycle[slot], targetCycle, this.triggerTime[slot], animationTime,
                        this.animationSpeed[slot]);
            } else {
                cycle = animationTime * this.animationSpeed[slot] + this.phase[slot];
                cycle -= (float) Math.floor(cycle);
            }
            int bucket = Math.min((int) (cycle * group.poseTokens.length), group.poseTokens.length - 1);
            this.poseMatrix
                    .set(localView)
                    .translate(relativeX, relativeY, relativeZ)
                    .rotateY(this.yawSteps[slot] * ((float) Math.PI * 0.5f));

            ChaosGpuWorldRenderDispatcher.enqueue(
                    group.renderType,
                    group.mesh,
                    group.texture,
                    null,
                    this.poseMatrix,
                    this.packedLight[slot],
                    null,
                    group.poseTokens[bucket],
                    null,
                    0.0f,
                    OverlayTexture.NO_OVERLAY,
                    ChaosShaderRenderPhase.BLOCK_ENTITIES,
                    1.0f);
        }

        RenderSystem.setShaderColor(previousColor[0], previousColor[1], previousColor[2], previousColor[3]);
        if (ChaosGpuRenderRuntime.isShaderPackPipelineActive()) {
            ChaosGpuWorldRenderDispatcher.flushShaderPackMain(ChaosShaderRenderPhase.BLOCK_ENTITIES);
        }
    }

    @Override
    public void close() {
        clear();
    }

    private int allocate() {
        if (this.freeCount > 0) {
            return this.freeSlots[--this.freeCount];
        }
        if (this.highWater == this.drawSlot.length) {
            grow(this.highWater + (this.highWater >> 1) + 256);
        }
        return this.highWater++;
    }

    private void grow(int capacity) {
        int oldCapacity = this.drawSlot.length;
        this.blockX = Arrays.copyOf(this.blockX, capacity);
        this.blockY = Arrays.copyOf(this.blockY, capacity);
        this.blockZ = Arrays.copyOf(this.blockZ, capacity);
        this.drawSlot = Arrays.copyOf(this.drawSlot, capacity);
        Arrays.fill(this.drawSlot, oldCapacity, capacity, -1);
        this.tint = Arrays.copyOf(this.tint, capacity);
        this.packedLight = Arrays.copyOf(this.packedLight, capacity);
        this.yawSteps = Arrays.copyOf(this.yawSteps, capacity);
        this.offsetX = Arrays.copyOf(this.offsetX, capacity);
        this.offsetY = Arrays.copyOf(this.offsetY, capacity);
        this.offsetZ = Arrays.copyOf(this.offsetZ, capacity);
        this.phase = Arrays.copyOf(this.phase, capacity);
        this.animationSpeed = Arrays.copyOf(this.animationSpeed, capacity);
        this.triggerTime = Arrays.copyOf(this.triggerTime, capacity);
        this.startCycle = Arrays.copyOf(this.startCycle, capacity);
        this.triggered = Arrays.copyOf(this.triggered, capacity);
        this.targetOpen = Arrays.copyOf(this.targetOpen, capacity);
    }

    private record DrawKey(
            BakedGeoModel model,
            @Nullable String clipName,
            ResourceLocation texture,
            RenderType renderType
    ) {
    }

    private record PoseKey(DrawKey drawKey, int bucket) {
    }

    private record DrawGroup(
            ChaosGpuGeoMesh mesh,
            ResourceLocation texture,
            RenderType renderType,
            float boundingRadius,
            float[][] rawPoses,
            PoseKey[] poseKeys,
            Object[] poseTokens
    ) {
    }
}
