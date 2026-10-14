package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.render.ChaosModelRenderSettings;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.engine.ChaosEngineSpaces;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.engine.render.ChaosTints;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuAnimationPoseStorage;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuPoseDataCache;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuRenderRuntime;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuWorldRenderDispatcher;
import dev.elifian.chaoslib.common.gpu.render.ChaosShaderRenderPhase;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.FrustumIntersection;
import org.joml.Matrix4dc;
import org.joml.Matrix4f;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ClientOnly
public final class ChaosRetainedLegacyBackend implements ChaosRetainedRenderBackend {
    private static final int INITIAL_CAPACITY = 1024;

    private final List<DrawGroup> groups = new ArrayList<>();
    private final Map<DrawKey, Integer> groupByKey = new HashMap<>();
    private final FrustumIntersection frustum = new FrustumIntersection();
    private final Matrix4f combinedMatrix = new Matrix4f();
    private final Matrix4f poseMatrix = new Matrix4f();
    private final Matrix4f spaceRotation = new Matrix4f();
    private final Vector3d spacePosition = new Vector3d();
    private final ChaosEngineSpaces spaces = new ChaosEngineSpaces();

    private int[] blockX = new int[INITIAL_CAPACITY];
    private int[] blockY = new int[INITIAL_CAPACITY];
    private int[] blockZ = new int[INITIAL_CAPACITY];
    private int[] space = new int[INITIAL_CAPACITY];
    private int[] drawSlot = new int[INITIAL_CAPACITY];
    private int[] tint = new int[INITIAL_CAPACITY];
    private int[] packedLight = new int[INITIAL_CAPACITY];
    private float[] yawRadians = new float[INITIAL_CAPACITY];
    private float[] offsetX = new float[INITIAL_CAPACITY];
    private float[] offsetY = new float[INITIAL_CAPACITY];
    private float[] offsetZ = new float[INITIAL_CAPACITY];
    private float[] scale = new float[INITIAL_CAPACITY];
    private float[] effectX = new float[INITIAL_CAPACITY];
    private float[] effectY = new float[INITIAL_CAPACITY];
    private float[] effectZ = new float[INITIAL_CAPACITY];
    private float[] effectW = new float[INITIAL_CAPACITY];
    private float[] phase = new float[INITIAL_CAPACITY];
    private float[] animationSpeed = new float[INITIAL_CAPACITY];
    private float[] triggerTime = new float[INITIAL_CAPACITY];
    private float[] startCycle = new float[INITIAL_CAPACITY];
    private boolean[] triggered = new boolean[INITIAL_CAPACITY];
    private float[] targetCycle = new float[INITIAL_CAPACITY];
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
            float boundingRadius,
            ResourceLocation modelId
    ) {
        DrawKey key = new DrawKey(model, clipName, texture, renderType, effect);
        Integer existing = this.groupByKey.get(key);
        if (existing != null) {
            return existing;
        }

        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(model);
        GeoAnimationData.AnimationClip clip = animationData == null || clipName == null
                ? null
                : animationData.get(clipName);
        int bucketCount = clip == null ? 1 : ChaosModelRenderSettings.poseBuckets(modelId);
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
                mesh, texture, renderType, effect, boundingRadius, rawPoses, poseKeys, new Object[bucketCount]));
        this.groupByKey.put(key, slot);
        return slot;
    }

    @Override
    public int addInstance(
            int drawSlot,
            int blockX,
            int blockY,
            int blockZ,
            float offsetX,
            float offsetY,
            float offsetZ,
            float scale,
            float phaseSeconds,
            float animationSpeed,
            int tint,
            int packedLight,
            float yawDegrees,
            int[] faceLight,
            int cullMask,
            boolean triggered,
            float restingCycle,
            float effectX,
            float effectY,
            float effectZ,
            float effectW
    ) {
        int slot = allocate();
        this.blockX[slot] = blockX;
        this.blockY[slot] = blockY;
        this.blockZ[slot] = blockZ;
        this.space[slot] = this.spaces.acquire(Minecraft.getInstance().level, blockX, blockY, blockZ);
        this.drawSlot[slot] = drawSlot;
        this.offsetX[slot] = offsetX;
        this.offsetY[slot] = offsetY;
        this.offsetZ[slot] = offsetZ;
        this.scale[slot] = scale;
        this.phase[slot] = phaseSeconds;
        this.animationSpeed[slot] = animationSpeed;
        this.tint[slot] = tint;
        this.packedLight[slot] = packedLight;
        this.yawRadians[slot] = (float) Math.toRadians(yawDegrees);
        this.triggered[slot] = triggered;
        this.targetCycle[slot] = restingCycle;
        this.triggerTime[slot] = ChaosEngineConfig.currentAnimationSeconds();
        this.startCycle[slot] = restingCycle;
        this.effectX[slot] = effectX;
        this.effectY[slot] = effectY;
        this.effectZ[slot] = effectZ;
        this.effectW[slot] = effectW;
        return slot;
    }

    @Override
    public void retrigger(int instanceSlot, float targetCycle) {
        if (instanceSlot < 0 || instanceSlot >= this.highWater
                || this.drawSlot[instanceSlot] < 0 || !this.triggered[instanceSlot]) {
            return;
        }

        float now = ChaosEngineConfig.currentAnimationSeconds();
        float previousTarget = this.targetCycle[instanceSlot];
        this.startCycle[instanceSlot] = ChaosEngineBlockTable.interpolateTriggeredCycle(
                this.startCycle[instanceSlot], previousTarget, this.triggerTime[instanceSlot], now,
                this.animationSpeed[instanceSlot]);
        this.triggerTime[instanceSlot] = now;
        this.targetCycle[instanceSlot] = Math.max(0.0f, Math.min(1.0f, targetCycle));
    }
    @Override
    public float animationCycle(int instanceSlot) {
        float now = ChaosEngineConfig.currentAnimationSeconds();
        if (this.triggered[instanceSlot]) {
            float targetCycle = this.targetCycle[instanceSlot];
            return ChaosEngineBlockTable.interpolateTriggeredCycle(
                    this.startCycle[instanceSlot], targetCycle, this.triggerTime[instanceSlot], now,
                    this.animationSpeed[instanceSlot]);
        }
        float cycle = now * this.animationSpeed[instanceSlot] + this.phase[instanceSlot];
        return cycle - (float) Math.floor(cycle);
    }


    @Override
    public void removeInstance(int drawSlot, int instanceSlot) {
        if (instanceSlot < 0 || instanceSlot >= this.highWater || this.drawSlot[instanceSlot] < 0) {
            return;
        }
        this.drawSlot[instanceSlot] = -1;
        this.spaces.release(this.space[instanceSlot]);
        this.space[instanceSlot] = ChaosEngineSpaces.WORLD;
        if (this.freeCount == this.freeSlots.length) {
            this.freeSlots = Arrays.copyOf(this.freeSlots, this.freeSlots.length * 2);
        }
        this.freeSlots[this.freeCount++] = instanceSlot;
    }

    @Override
    public void clear() {
        Arrays.fill(this.drawSlot, 0, this.highWater, -1);
        Arrays.fill(this.space, 0, this.highWater, ChaosEngineSpaces.WORLD);
        this.spaces.clear();
        this.groups.clear();
        this.groupByKey.clear();
        this.highWater = 0;
        this.freeCount = 0;
    }

    @Override
    public void prepare(ChaosWorldRenderContext context) {
    }

    @Override
    public void render(ChaosWorldRenderContext context) {
        Camera camera = context.camera();
        if (camera == null || context.poseStack() == null || this.highWater == 0) {
            return;
        }

        ChaosGpuHostGlobals host = ChaosGpu.executor().hostGlobals();
        Matrix4f localView = context.poseStack().last().pose();
        this.combinedMatrix
                .set(context.projectionMatrix())
                .mul(host.modelViewMatrix())
                .mul(localView);
        this.frustum.set(this.combinedMatrix);

        double cameraX = camera.getPosition().x;
        double cameraY = camera.getPosition().y;
        double cameraZ = camera.getPosition().z;
        float maxDistance = ChaosEngineConfig.getBlockRenderDistanceBlocks();
        float maxDistanceSquared = maxDistance * maxDistance;
        float animationTime = ChaosEngineConfig.currentAnimationSeconds();
        float[] previousColor = host.shaderColor().clone();
        this.spaces.update(context.partialTick());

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
            Matrix4dc storageToWorld = this.spaces.plotToWorld(this.space[slot]);
            Vector3d position = this.spacePosition.set(this.blockX[slot] + (double) this.offsetX[slot],
                    this.blockY[slot] + (double) this.offsetY[slot], this.blockZ[slot] + (double) this.offsetZ[slot]);
            if (storageToWorld != null) {
                storageToWorld.transformPosition(position);
            }
            float relativeX = (float) (position.x - cameraX);
            float relativeY = (float) (position.y - cameraY);
            float relativeZ = (float) (position.z - cameraZ);
            float distanceSquared = relativeX * relativeX + relativeY * relativeY + relativeZ * relativeZ;
            if (distanceSquared > maxDistanceSquared
                    || !this.frustum.testSphere(relativeX, relativeY, relativeZ, group.boundingRadius)) {
                continue;
            }

            int packedTint = this.tint[slot];
            if (group.effect != null) {
                ChaosShaderEffect.Applied applied = group.effect.with(
                        this.effectX[slot], this.effectY[slot], this.effectZ[slot], this.effectW[slot]);
                packedTint = ChaosTints.multiply(packedTint, group.effect.fallbackTint(applied, animationTime));
            }
            RenderSystem.setShaderColor(
                    ((packedTint >>> 24) & 0xFF) / 255.0f,
                    ((packedTint >>> 16) & 0xFF) / 255.0f,
                    ((packedTint >>> 8) & 0xFF) / 255.0f,
                    (packedTint & 0xFF) / 255.0f);

            float cycle;
            if (this.triggered[slot]) {
                float targetCycle = this.targetCycle[slot];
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
                    .translate(relativeX, relativeY, relativeZ);
            if (storageToWorld != null) {
                this.poseMatrix.mul(this.spaceRotation.set(storageToWorld).setTranslation(0.0f, 0.0f, 0.0f));
            }
            this.poseMatrix
                    .rotateY(this.yawRadians[slot])
                    .scale(this.scale[slot]);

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
        this.space = Arrays.copyOf(this.space, capacity);
        this.drawSlot = Arrays.copyOf(this.drawSlot, capacity);
        Arrays.fill(this.drawSlot, oldCapacity, capacity, -1);
        this.tint = Arrays.copyOf(this.tint, capacity);
        this.packedLight = Arrays.copyOf(this.packedLight, capacity);
        this.yawRadians = Arrays.copyOf(this.yawRadians, capacity);
        this.offsetX = Arrays.copyOf(this.offsetX, capacity);
        this.offsetY = Arrays.copyOf(this.offsetY, capacity);
        this.offsetZ = Arrays.copyOf(this.offsetZ, capacity);
        this.scale = Arrays.copyOf(this.scale, capacity);
        this.effectX = Arrays.copyOf(this.effectX, capacity);
        this.effectY = Arrays.copyOf(this.effectY, capacity);
        this.effectZ = Arrays.copyOf(this.effectZ, capacity);
        this.effectW = Arrays.copyOf(this.effectW, capacity);
        this.phase = Arrays.copyOf(this.phase, capacity);
        this.animationSpeed = Arrays.copyOf(this.animationSpeed, capacity);
        this.triggerTime = Arrays.copyOf(this.triggerTime, capacity);
        this.startCycle = Arrays.copyOf(this.startCycle, capacity);
        this.triggered = Arrays.copyOf(this.triggered, capacity);
        this.targetCycle = Arrays.copyOf(this.targetCycle, capacity);
    }

    private record DrawKey(
            BakedGeoModel model,
            @Nullable String clipName,
            ResourceLocation texture,
            RenderType renderType,
            @Nullable ChaosShaderEffect effect
    ) {
    }

    private record PoseKey(DrawKey drawKey, int bucket) {
    }

    private record DrawGroup(
            ChaosGpuGeoMesh mesh,
            ResourceLocation texture,
            RenderType renderType,
            @Nullable ChaosShaderEffect effect,
            float boundingRadius,
            float[][] rawPoses,
            PoseKey[] poseKeys,
            Object[] poseTokens
    ) {
    }
}
