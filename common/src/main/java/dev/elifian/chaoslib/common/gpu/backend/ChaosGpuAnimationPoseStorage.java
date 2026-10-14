package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBarrier;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPrimitive;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInputDescriptor;
import dev.elifian.chaoslib.common.gpu.animation.ChaosGpuAnimationPayload;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderFrameClock;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.*;
import java.util.function.Function;

@ClientOnly
public final class ChaosGpuAnimationPoseStorage {
    private static final ThreadLocal<RequestUploadBuffer> REQUEST_UPLOAD_BUFFER =
            ThreadLocal.withInitial(RequestUploadBuffer::new);
    private static int batchUploadTag;
    private static final int MAX_CACHED_POSES_PER_STATE = 16;
    private static final float[] EMPTY_TEXTURE_BUFFER_UPLOAD = new float[4];
    private static final String COMPUTE_SHADER = "assets/chaoslib/shaders/internal/animation_sample/compute.comp";
    private static final String TRANSFORM_FEEDBACK_SHADER =
            "assets/chaoslib/shaders/internal/animation_sample/transform_feedback.vsh";
    private static final String TRANSFORM_FEEDBACK_FRAGMENT_SHADER =
            "assets/chaoslib/shaders/internal/transform_feedback/passthrough_140.fsh";
    private static final Map<ChaosGpuAnimationPayload, PayloadState> PAYLOAD_CACHE = new IdentityHashMap<>();
    private static final Map<ChaosGpuGeoMesh, MeshState> MESH_CACHE = new IdentityHashMap<>();
    private static final ThreadLocal<UploadBuffer> FLOAT_UPLOAD_BUFFER = ThreadLocal.withInitial(UploadBuffer::new);
    private static ActiveStateTextureSet scratchActiveStateTextures;
    private static final ChaosGpuHostState HOST_STATE = new ChaosGpuHostState();
    private static final ChaosGpuBindings BINDINGS = new ChaosGpuBindings();
    private static ChaosGpuPipeline computeProgram;
    private static int computeClipSamplerLocation = -1;
    private static int computeChannelSamplerLocation = -1;
    private static int computeKeyframeSamplerLocation = -1;
    private static int computeBoneDefinitionSamplerLocation = -1;
    private static int computeActiveStateSamplerLocation = -1;
    private static int computeTransitionPoseSamplerLocation = -1;
    private static int computeRuntimeChannelSamplerLocation = -1;
    private static int computeControllerStateSamplerLocation = -1;
    private static int computeBoneCountLocation = -1;
    private static int computeRequestCountLocation = -1;
    private static int computeActiveStateStrideLocation = -1;
    private static int computeControllerStateStrideLocation = -1;
    private static int computeTransitionPoseStrideLocation = -1;
    private static int computeRuntimeChannelStrideLocation = -1;
    private static final Map<Object, BatchGroupState> BATCH_GROUP_STATES = new HashMap<>();
    private static final Object SINGLE_DISPATCH_GROUP_KEY = new Object();
    private static final Map<FramePoseKey, LocalPoseHandle> FRAME_POSE_DEDUP = new HashMap<>();
    private static ChaosGpuPipeline transformFeedbackProgram;
    private static int tfClipSamplerLocation = -1;
    private static int tfChannelSamplerLocation = -1;
    private static int tfKeyframeSamplerLocation = -1;
    private static int tfBoneDefinitionSamplerLocation = -1;
    private static int tfActiveStateSamplerLocation = -1;
    private static int tfTransitionPoseSamplerLocation = -1;
    private static int tfRuntimeChannelSamplerLocation = -1;
    private static int tfControllerStateSamplerLocation = -1;
    private static int tfBoneCountLocation = -1;
    private static int tfControllerStateCountLocation = -1;

    private ChaosGpuAnimationPoseStorage() {
    }

    public static boolean isSupported() {
        return backendMode() != BackendMode.NONE;
    }

    public static @Nullable ChaosGpuTexture textureIdFor(@Nullable Object localPoseHandle) {
        return localPoseHandle instanceof LocalPoseHandle handle ? handle.textureId() : null;
    }

    public static @Nullable ChaosGpuBuffer bufferIdFor(@Nullable Object localPoseHandle) {
        return localPoseHandle instanceof LocalPoseHandle handle ? handle.bufferId() : null;
    }

    public static int poseBaseFor(@Nullable Object localPoseHandle) {
        return localPoseHandle instanceof LocalPoseHandle handle ? handle.poseBase() : 0;
    }

    public static @Nullable LocalPoseHandle prepareUploadedPoseToken(ChaosGpuGeoMesh mesh, float[] localPoseData,
            Object poseCacheKey) {
        return prepareUploadedPoseToken(mesh, localPoseData, poseCacheKey, null);
    }

    public static @Nullable LocalPoseHandle prepareUploadedPoseToken(ChaosGpuGeoMesh mesh, float[] localPoseData,
            Object poseCacheKey, @Nullable Object stableOwnerKey) {
        if (!ChaosGpuRuntimePolicy.isTextureBufferSupported()) {
            return null;
        }

        MeshState meshState = getOrCreateMeshState(mesh);
        if (stableOwnerKey != null) {
            OwnedPose ownedPose = meshState.acquireOwnedUploadedPose(stableOwnerKey, mesh.getIndexedBones().size());
            if (!ownedPose.matches(poseCacheKey)) {
                uploadLocalPoseData(ownedPose.pose().bufferId(), localPoseData);
                ownedPose.updatePoseKey(poseCacheKey);
                ChaosGpuBoneResolveDispatcher.invalidateLocalPose(ownedPose.pose().handle(),
                        ownedPose.pose().textureId());
            }
            return ownedPose.pose().handle();
        }

        Object cacheKey = new UploadedPoseCacheKey(poseCacheKey);
        CachedPose cachedPose = meshState.cachedPose(cacheKey);
        if (cachedPose != null) {
            return cachedPose.handle();
        }
        cachedPose = meshState.acquirePose(cacheKey, mesh.getIndexedBones().size());
        uploadLocalPoseData(cachedPose.bufferId(), localPoseData);
        ChaosGpuBoneResolveDispatcher.invalidateLocalPose(cachedPose.handle(), cachedPose.textureId());
        return cachedPose.handle();
    }

    public static @Nullable LocalPoseHandle prepareRestPoseToken(ChaosGpuGeoMesh mesh) {
        if (!ChaosGpuRuntimePolicy.isTextureBufferSupported()) {
            return null;
        }

        MeshState meshState = getOrCreateMeshState(mesh);
        CachedPose cachedPose = meshState.cachedPose(RestPoseCacheKey.INSTANCE);
        if (cachedPose != null) {
            return cachedPose.handle();
        }

        cachedPose = meshState.acquirePose(RestPoseCacheKey.INSTANCE, mesh.getIndexedBones().size());
        uploadRestPoseData(mesh, cachedPose.bufferId());
        ChaosGpuBoneResolveDispatcher.invalidateLocalPose(cachedPose.handle(), cachedPose.textureId());
        return cachedPose.handle();
    }

    public static void invalidateAll() {
        ChaosGpuPoseSlotStore.invalidateAll();
        for (PayloadState state : PAYLOAD_CACHE.values()) {
            state.close();
        }
        PAYLOAD_CACHE.clear();
        for (MeshState state : MESH_CACHE.values()) {
            state.close();
        }
        MESH_CACHE.clear();
        if (scratchActiveStateTextures != null) {
            scratchActiveStateTextures.close();
            scratchActiveStateTextures = null;
        }
        if (computeProgram != null) {
            computeProgram.close();
            computeProgram = null;
        }
        if (transformFeedbackProgram != null) {
            transformFeedbackProgram.close();
            transformFeedbackProgram = null;
        }
        computeClipSamplerLocation = -1;
        computeChannelSamplerLocation = -1;
        computeKeyframeSamplerLocation = -1;
        computeBoneDefinitionSamplerLocation = -1;
        computeActiveStateSamplerLocation = -1;
        computeTransitionPoseSamplerLocation = -1;
        computeRuntimeChannelSamplerLocation = -1;
        computeControllerStateSamplerLocation = -1;
        computeBoneCountLocation = -1;
        computeRequestCountLocation = -1;
        computeActiveStateStrideLocation = -1;
        computeControllerStateStrideLocation = -1;
        computeTransitionPoseStrideLocation = -1;
        computeRuntimeChannelStrideLocation = -1;
        for (BatchGroupState groupState : BATCH_GROUP_STATES.values()) {
            groupState.close();
        }
        BATCH_GROUP_STATES.clear();
        tfClipSamplerLocation = -1;
        tfChannelSamplerLocation = -1;
        tfKeyframeSamplerLocation = -1;
        tfBoneDefinitionSamplerLocation = -1;
        tfActiveStateSamplerLocation = -1;
        tfTransitionPoseSamplerLocation = -1;
        tfRuntimeChannelSamplerLocation = -1;
        tfControllerStateSamplerLocation = -1;
        tfBoneCountLocation = -1;
        tfControllerStateCountLocation = -1;
    }

    public static final class LocalPoseHandle {
        private final ChaosGpuBuffer bufferId;
        private final ChaosGpuTexture textureId;
        private final int poseBase;
        private final boolean arenaBacked;

        private LocalPoseHandle(ChaosGpuBuffer bufferId, ChaosGpuTexture textureId) {
            this.bufferId = bufferId;
            this.textureId = textureId;
            this.poseBase = 0;
            this.arenaBacked = false;
        }

        private LocalPoseHandle(int poseBase) {
            this.bufferId = null;
            this.textureId = null;
            this.poseBase = poseBase;
            this.arenaBacked = true;
        }

        public ChaosGpuBuffer bufferId() {
            return this.arenaBacked ? ChaosGpuPoseArena.getBufferId() : this.bufferId;
        }

        public ChaosGpuTexture textureId() {
            return this.arenaBacked ? ChaosGpuPoseArena.getTextureId() : this.textureId;
        }

        public int poseBase() {
            return this.poseBase;
        }
    }

    public static <T extends GeoAnimatable> @Nullable LocalPoseHandle preparePoseToken(
            ChaosGpuGeoMesh mesh,
            @Nullable GeoAnimationData animationData,
            ChaosGpuAnimationPayload payload,
            Iterable<? extends AnimationPlaybackController<T>> controllers,
            double animationTick,
            @Nullable AnimationState<T> animationState,
            Function<String, Optional<GeoBone>> boneResolver,
            @Nullable GpuProceduralPoseLayer proceduralLayer
    ) {
        return preparePoseToken(mesh, animationData, payload, controllers, animationTick, animationState, boneResolver,
                proceduralLayer, null);
    }

    public static <T extends GeoAnimatable> @Nullable LocalPoseHandle preparePoseToken(
            ChaosGpuGeoMesh mesh,
            @Nullable GeoAnimationData animationData,
            ChaosGpuAnimationPayload payload,
            Iterable<? extends AnimationPlaybackController<T>> controllers,
            double animationTick,
            @Nullable AnimationState<T> animationState,
            Function<String, Optional<GeoBone>> boneResolver,
            @Nullable GpuProceduralPoseLayer proceduralLayer,
            @Nullable Object poseCacheKey
    ) {
        BackendMode backendMode = backendMode();
        if (backendMode == BackendMode.NONE) {
            return null;
        }

        if (payload.isEmpty() && proceduralLayer == null) {
            return null;
        }

        Object owner = animationState != null ? animationState.getAnimatable() : null;
        boolean retained = owner != null && ChaosGpuPoseSlotStore.isSupported();
        MeshState meshState = getOrCreateMeshState(mesh);
        Object fastAnimationKey = poseCacheKey == null ? null : new AnimationPoseKey(backendMode, payload,
                poseCacheKey);

        ChaosGpuPoseSlotStore.Slot slot = null;
        if (retained) {
            slot = ChaosGpuPoseSlotStore.acquire(mesh, owner, mesh.getIndexedBones().size());
            if (slot != null && fastAnimationKey != null && slot.holds(fastAnimationKey)) {
                return (LocalPoseHandle) slot.poseHandle();
            }
        }

        if (!retained && fastAnimationKey != null) {
            CachedPose existingPose = meshState.cachedPose(fastAnimationKey);
            if (existingPose != null) {
                return existingPose.handle();
            }
        }

        ActiveStateCollection activeStateCollection = collectActiveStates(animationData, payload, controllers,
                animationTick, animationState, boneResolver, mesh, proceduralLayer);
        if (activeStateCollection.clipStates().isEmpty() && !activeStateCollection.hasTransitionPoseData()) {
            return null;
        }

        Object animationKey = fastAnimationKey != null ? fastAnimationKey : new AnimationPoseKey(backendMode, payload,
                activeStateKey(activeStateCollection));

        if (retained && slot != null) {
            if (slot.holds(animationKey)) {
                return (LocalPoseHandle) slot.poseHandle();
            }

            LocalPoseHandle sharedHandle = FRAME_POSE_DEDUP.get(new FramePoseKey(mesh, animationKey));
            if (sharedHandle != null) {
                return sharedHandle;
            }

            if (!ensureComputeProgram()) {
                return null;
            }

            ChaosGpuAnimationBatchScheduler.submit(mesh, payload, slot.poseBase(), activeStateCollection);

            LocalPoseHandle handle = new LocalPoseHandle(slot.poseBase());
            slot.update(animationKey, handle);
            FRAME_POSE_DEDUP.put(new FramePoseKey(mesh, animationKey), handle);
            ChaosGpuBoneResolveDispatcher.invalidateLocalPose(handle, ChaosGpuPoseArena.getTextureId());
            return handle;
        }

        CachedPose existingPose = meshState.cachedPose(animationKey);
        if (existingPose != null) {
            return existingPose.handle();
        }

        if (!ensureProgram(backendMode)) {
            return null;
        }

        PayloadState payloadState = getOrCreatePayloadState(payload);
        CachedPose cachedPose = meshState.acquirePose(animationKey, mesh.getIndexedBones().size());
        boolean dispatched = switch (backendMode) {
            case COMPUTE ->
                    dispatchCompute(payloadState, meshState, cachedPose, activeStateCollection,
                            mesh.getIndexedBones().size());
            case TRANSFORM_FEEDBACK ->
                    dispatchTransformFeedback(payloadState, meshState, cachedPose, activeStateCollection,
                            mesh.getIndexedBones().size());
            case NONE -> false;
        };
        if (!dispatched) {
            return null;
        }

        return cachedPose.handle();
    }

    public static void beginFrame() {
        FRAME_POSE_DEDUP.clear();
    }

    public static void ensureBatchFlushed() {
        if (!ChaosGpuAnimationBatchScheduler.hasPendingWork()) {
            return;
        }

        if (!ensureComputeProgram()) {
            ChaosGpuAnimationBatchScheduler.discardPending();
            return;
        }

        ChaosGpuAnimationBatchScheduler.flush(ChaosGpuAnimationPoseStorage::dispatchGroup);
    }

    private static void dispatchGroup(
            ChaosGpuGeoMesh mesh,
            ChaosGpuAnimationPayload payload,
            List<ChaosGpuAnimationBatchScheduler.PendingRequest> requests) {
        ChaosGpuBuffer arenaBuffer = ChaosGpuPoseArena.getBufferId();
        int boneCount = mesh.getIndexedBones().size();
        if (arenaBuffer == null || boneCount <= 0) {
            return;
        }

        MeshState meshState = getOrCreateMeshState(mesh);
        PayloadState payloadState = getOrCreatePayloadState(payload);
        BatchGroupState groupState = getOrCreateBatchGroupState(mesh, payload);
        BatchStrides strides = uploadBatchState(groupState, requests, boneCount);

        ChaosGpu.executor().captureHostState(HOST_STATE, ChaosGpuHostState.PIPELINE);
        try (ChaosGpuComputePass pass = ChaosGpu.executor()
                .beginComputePass("ChaosGpuAnimationPoseStorage.dispatchGroup")) {
            pass.setPipeline(computeProgram);
            try {
                if (!bindComputeState(pass, payloadState, meshState, groupState, strides, boneCount, requests.size())) {
                    return;
                }

                pass.bind(BINDINGS.clear().storage(0, arenaBuffer).storage(1, groupState.requestBufferId()));
                pass.dispatch(
                        Math.max(1, (boneCount + ChaosGpuLayout.WORKGROUP_ANIMATION
                                - 1) / ChaosGpuLayout.WORKGROUP_ANIMATION),
                        requests.size(),
                        1
                );
                pass.barrier(ChaosGpuBarrier.SHADER_STORAGE
                        | ChaosGpuBarrier.TEXTURE_FETCH
                        | ChaosGpuBarrier.TEXTURE_UPDATE
                        | ChaosGpuBarrier.BUFFER_UPDATE);
                ChaosGpu.executor().failIfErrored("ChaosGpuAnimationPoseStorage.dispatchGroup.dispatch");
            } finally {
                pass.bind(BINDINGS.clear().storage(0, null).storage(1, null));
                unbindInternalSamplers(pass);
            }
        } finally {
            ChaosGpu.executor().restoreHostState(HOST_STATE);
        }
    }

    private static BatchStrides uploadBatchState(
            BatchGroupState groupState,
            List<ChaosGpuAnimationBatchScheduler.PendingRequest> requests,
            int boneCount) {
        int maxActiveStates = 1;
        int maxControllerStates = 1;
        int maxRuntimeTexels = 1;
        for (ChaosGpuAnimationBatchScheduler.PendingRequest request : requests) {
            ActiveStateCollection collection = (ActiveStateCollection) request.activeStateCollection();
            maxActiveStates = Math.max(maxActiveStates, collection.clipStates().size());
            maxControllerStates = Math.max(maxControllerStates, collection.controllerStates().size());
            maxRuntimeTexels = Math.max(maxRuntimeTexels, collection.runtimeChannelData().length / 4);
        }

        int transitionStride = maxControllerStates * boneCount * 3;
        int requestCount = requests.size();
        float[] activeStateData = new float[requestCount * maxActiveStates * 4];
        float[] controllerStateData = new float[requestCount * maxControllerStates * 4];
        float[] transitionPoseData = new float[requestCount * transitionStride * 4];
        float[] runtimeChannelData = new float[requestCount * maxRuntimeTexels * 4];
        int[] requestData = new int[requestCount * 4];

        for (int requestIndex = 0; requestIndex < requestCount; requestIndex++) {
            ChaosGpuAnimationBatchScheduler.PendingRequest request = requests.get(requestIndex);
            ActiveStateCollection collection = (ActiveStateCollection) request.activeStateCollection();

            List<ActiveClipState> clipStates = collection.clipStates();
            int activeStateOffset = requestIndex * maxActiveStates * 4;
            for (int i = 0; i < clipStates.size(); i++) {
                ActiveClipState state = clipStates.get(i);
                int offset = activeStateOffset + i * 4;
                activeStateData[offset] = state.clipIndex();
                activeStateData[offset + 1] = state.localTimeSeconds();
                activeStateData[offset + 2] = state.weight();
                activeStateData[offset + 3] = state.runtimeSampleStart();
            }

            List<ControllerState> controllerStates = collection.controllerStates();
            int controllerStateOffset = requestIndex * maxControllerStates * 4;
            for (int i = 0; i < controllerStates.size(); i++) {
                ControllerState state = controllerStates.get(i);
                int offset = controllerStateOffset + i * 4;
                controllerStateData[offset] = state.stateStart();
                controllerStateData[offset + 1] = state.stateCount();
                controllerStateData[offset + 2] = state.blendMode();
                controllerStateData[offset + 3] = 0.0f;
            }

            float[] transitionChunk = collection.transitionPoseData();
            System.arraycopy(
                    transitionChunk,
                    0,
                    transitionPoseData,
                    requestIndex * transitionStride * 4,
                    Math.min(transitionChunk.length, transitionStride * 4)
            );

            float[] runtimeChunk = collection.runtimeChannelData();
            System.arraycopy(
                    runtimeChunk,
                    0,
                    runtimeChannelData,
                    requestIndex * maxRuntimeTexels * 4,
                    Math.min(runtimeChunk.length, maxRuntimeTexels * 4)
            );

            requestData[requestIndex * 4] = request.poseBase();
            requestData[requestIndex * 4 + 1] = controllerStates.size();
        }

        groupState.uploadStates(activeStateData, controllerStateData, transitionPoseData, runtimeChannelData,
                requestData);
        return new BatchStrides(maxActiveStates, maxControllerStates, transitionStride, maxRuntimeTexels);
    }

    private static BatchGroupState getOrCreateBatchGroupState(ChaosGpuGeoMesh mesh, ChaosGpuAnimationPayload payload) {
        return getOrCreateBatchGroupState(new BatchGroupKey(mesh, payload));
    }

    private static BatchGroupState getOrCreateBatchGroupState(Object groupKey) {
        return BATCH_GROUP_STATES.computeIfAbsent(groupKey, ignored -> new BatchGroupState());
    }

    private record BatchStrides(
            int activeStateStride,
            int controllerStateStride,
            int transitionPoseStride,
            int runtimeChannelStride
    ) {
    }

    private record BatchGroupKey(ChaosGpuGeoMesh mesh, ChaosGpuAnimationPayload payload) {
    }

    private record FramePoseKey(ChaosGpuGeoMesh mesh, Object animationKey) {
    }

    public static void prewarm() {
        ensureProgram(backendMode());
    }

    private static BackendMode backendMode() {
        return switch (ChaosGpuRuntimePolicy.getAnimationBackendMode()) {
            case COMPUTE -> BackendMode.COMPUTE;
            case TRANSFORM_FEEDBACK -> BackendMode.TRANSFORM_FEEDBACK;
            case NONE -> BackendMode.NONE;
        };
    }

    private static boolean ensureProgram(BackendMode backendMode) {
        return switch (backendMode) {
            case COMPUTE -> ensureComputeProgram();
            case TRANSFORM_FEEDBACK -> ensureTransformFeedbackProgram();
            case NONE -> false;
        };
    }

    private static boolean dispatchCompute(PayloadState payloadState, MeshState meshState, CachedPose cachedPose,
            ActiveStateCollection activeStateCollection, int boneCount) {
        return dispatchCompute(payloadState, meshState, cachedPose.bufferId(), 0, activeStateCollection, boneCount);
    }

    private static boolean dispatchCompute(PayloadState payloadState, MeshState meshState,
            ChaosGpuBuffer outputBufferId, int poseBase, ActiveStateCollection activeStateCollection, int boneCount) {
        BatchGroupState groupState = getOrCreateBatchGroupState(SINGLE_DISPATCH_GROUP_KEY);
        BatchStrides strides = uploadBatchState(
                groupState,
                List.of(new ChaosGpuAnimationBatchScheduler.PendingRequest(poseBase, activeStateCollection)),
                boneCount
        );

        ChaosGpu.executor().captureHostState(HOST_STATE, ChaosGpuHostState.PIPELINE);
        try (ChaosGpuComputePass pass = ChaosGpu.executor()
                .beginComputePass("ChaosGpuAnimationPoseStorage.dispatchCompute")) {
            pass.setPipeline(computeProgram);
            try {
                if (!bindComputeState(pass, payloadState, meshState, groupState, strides, boneCount, 1)) {
                    return false;
                }

                pass.bind(BINDINGS.clear().storage(0, outputBufferId).storage(1, groupState.requestBufferId()));
                pass.dispatch(Math.max(1, (boneCount + ChaosGpuLayout.WORKGROUP_ANIMATION
                        - 1) / ChaosGpuLayout.WORKGROUP_ANIMATION), 1, 1);
                pass.barrier(ChaosGpuBarrier.SHADER_STORAGE
                        | ChaosGpuBarrier.TEXTURE_FETCH
                        | ChaosGpuBarrier.TEXTURE_UPDATE
                        | ChaosGpuBarrier.BUFFER_UPDATE);
                return !ChaosGpu.executor().failIfErrored("ChaosGpuAnimationPoseStorage.dispatchCompute.dispatch");
            } finally {
                pass.bind(BINDINGS.clear().storage(0, null).storage(1, null));
                unbindInternalSamplers(pass);
            }
        } finally {
            ChaosGpu.executor().restoreHostState(HOST_STATE);
        }
    }

    private static boolean bindComputeState(
            ChaosGpuPass pass,
            PayloadState payloadState,
            MeshState meshState,
            BatchGroupState groupState,
            BatchStrides strides,
            int boneCount,
            int requestCount) {
        bindInternalSamplers(pass, payloadState, meshState, groupState.stateTextures());
        pass.uniformInt(computeClipSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_CLIPS);
        pass.uniformInt(computeChannelSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_CHANNELS);
        pass.uniformInt(computeKeyframeSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_KEYFRAMES);
        pass.uniformInt(computeBoneDefinitionSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_BONE_DEFINITIONS);
        pass.uniformInt(computeActiveStateSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_ACTIVE_STATE);
        pass.uniformInt(computeTransitionPoseSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_TRANSITION_POSE);
        pass.uniformInt(computeRuntimeChannelSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_RUNTIME_CHANNELS);
        pass.uniformInt(computeControllerStateSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_CONTROLLER_STATE);
        pass.uniformInt(computeBoneCountLocation, boneCount);
        pass.uniformInt(computeRequestCountLocation, requestCount);
        pass.uniformInt(computeActiveStateStrideLocation, strides.activeStateStride());
        pass.uniformInt(computeControllerStateStrideLocation, strides.controllerStateStride());
        pass.uniformInt(computeTransitionPoseStrideLocation, strides.transitionPoseStride());
        pass.uniformInt(computeRuntimeChannelStrideLocation, strides.runtimeChannelStride());
        return !ChaosGpu.executor().failIfErrored("ChaosGpuAnimationPoseStorage.bindComputeState");
    }

    private static boolean dispatchTransformFeedback(PayloadState payloadState, MeshState meshState,
            CachedPose cachedPose, ActiveStateCollection activeStateCollection, int boneCount) {
        ActiveStateTextureSet scratch = getOrCreateScratchActiveStateTextures();
        uploadActiveStateResources(activeStateCollection, scratch);

        ChaosGpu.executor().captureHostState(HOST_STATE, ChaosGpuHostState.PIPELINE);
        try (ChaosGpuRenderPass pass = ChaosGpu.executor()
                .beginRenderPass("ChaosGpuAnimationPoseStorage.dispatchTransformFeedback")) {
            pass.setPipeline(transformFeedbackProgram);
            try {
                bindInternalSamplers(pass, payloadState, meshState, scratch);
                pass.uniformInt(tfClipSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_CLIPS);
                pass.uniformInt(tfChannelSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_CHANNELS);
                pass.uniformInt(tfKeyframeSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_KEYFRAMES);
                pass.uniformInt(tfBoneDefinitionSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_BONE_DEFINITIONS);
                pass.uniformInt(tfActiveStateSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_ACTIVE_STATE);
                pass.uniformInt(tfTransitionPoseSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_TRANSITION_POSE);
                pass.uniformInt(tfRuntimeChannelSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_RUNTIME_CHANNELS);
                pass.uniformInt(tfControllerStateSamplerLocation, ChaosGpuLayout.UNIT_ANIMATION_CONTROLLER_STATE);
                pass.uniformInt(tfBoneCountLocation, boneCount);
                pass.uniformInt(tfControllerStateCountLocation, activeStateCollection.controllerStates().size());
                if (ChaosGpu.executor()
                        .failIfErrored("ChaosGpuAnimationPoseStorage.dispatchTransformFeedback.uniforms")) {
                    return false;
                }

                pass.rasterizerDiscard(true);
                pass.setVertexInput(meshState.vertexArrayId);
                pass.bind(BINDINGS.clear().feedback(0, cachedPose.bufferId()));
                pass.beginFeedback(ChaosGpuPrimitive.POINTS);
                pass.draw(ChaosGpuPrimitive.POINTS, 0, boneCount);
                pass.endFeedback();
                pass.bind(BINDINGS.clear().feedback(0, null));
                pass.setVertexInput(null);
                pass.rasterizerDiscard(false);
                ensureTransformFeedbackWritesVisible();
                return !ChaosGpu.executor()
                        .failIfErrored("ChaosGpuAnimationPoseStorage.dispatchTransformFeedback.draw");
            } finally {
                unbindInternalSamplers(pass);
            }
        } finally {
            ChaosGpu.executor().restoreHostState(HOST_STATE);
        }
    }

    private static void uploadActiveStateResources(
            ActiveStateCollection activeStateCollection,
            ActiveStateTextureSet scratch
    ) {
        List<ActiveClipState> activeStates = activeStateCollection.clipStates();
        float[] activeStateData = scratch.prepareActiveStateBuffer(activeStates.size() * 4);
        int activeStateHash = 1;
        for (int i = 0; i < activeStates.size(); i++) {
            ActiveClipState state = activeStates.get(i);
            int offset = i * 4;
            activeStateData[offset] = state.clipIndex();
            activeStateData[offset + 1] = state.localTimeSeconds();
            activeStateData[offset + 2] = state.weight();
            activeStateData[offset + 3] = state.runtimeSampleStart();
            activeStateHash = 31 * activeStateHash + Float.floatToIntBits(activeStateData[offset]);
            activeStateHash = 31 * activeStateHash + Float.floatToIntBits(activeStateData[offset + 1]);
            activeStateHash = 31 * activeStateHash + Float.floatToIntBits(activeStateData[offset + 2]);
            activeStateHash = 31 * activeStateHash + Float.floatToIntBits(activeStateData[offset + 3]);
        }
        scratch.uploadActiveState(activeStateData, activeStates.size() * 4, activeStateHash);
        scratch.uploadTransitionPose(activeStateCollection.transitionPoseData(),
                activeStateCollection.transitionPoseHash());
        scratch.uploadRuntimeChannels(activeStateCollection.runtimeChannelData(),
                activeStateCollection.runtimeChannelHash());

        List<ControllerState> controllerStates = activeStateCollection.controllerStates();
        float[] controllerStateData = scratch.prepareControllerStateBuffer(controllerStates.size() * 4);
        int controllerStateHash = 1;
        for (int i = 0; i < controllerStates.size(); i++) {
            ControllerState state = controllerStates.get(i);
            int offset = i * 4;
            controllerStateData[offset] = state.stateStart();
            controllerStateData[offset + 1] = state.stateCount();
            controllerStateData[offset + 2] = state.blendMode();
            controllerStateData[offset + 3] = 0.0f;
            controllerStateHash = 31 * controllerStateHash + Float.floatToIntBits(controllerStateData[offset]);
            controllerStateHash = 31 * controllerStateHash + Float.floatToIntBits(controllerStateData[offset + 1]);
            controllerStateHash = 31 * controllerStateHash + Float.floatToIntBits(controllerStateData[offset + 2]);
            controllerStateHash = 31 * controllerStateHash + Float.floatToIntBits(controllerStateData[offset + 3]);
        }
        scratch.uploadControllerStates(controllerStateData, controllerStates.size() * 4, controllerStateHash);
    }

    private static ActiveStateKey activeStateKey(ActiveStateCollection activeStateCollection) {
        List<ControllerState> controllerStates = activeStateCollection.controllerStates();
        List<ActiveClipState> activeStates = activeStateCollection.clipStates();
        int[] controllerKey = new int[controllerStates.size() * 3];
        for (int i = 0; i < controllerStates.size(); i++) {
            ControllerState state = controllerStates.get(i);
            int offset = i * 3;
            controllerKey[offset] = Math.round(state.stateStart());
            controllerKey[offset + 1] = Math.round(state.stateCount());
            controllerKey[offset + 2] = Float.floatToIntBits(state.blendMode());
        }

        int[] clipKey = new int[activeStates.size() * 4];
        for (int i = 0; i < activeStates.size(); i++) {
            ActiveClipState state = activeStates.get(i);
            int offset = i * 4;
            clipKey[offset] = Math.round(state.clipIndex());
            clipKey[offset + 1] = Math.round(state.localTimeSeconds() * 1000.0f);
            clipKey[offset + 2] = Math.round(state.weight() * 1000.0f);
            clipKey[offset + 3] = Math.round(state.runtimeSampleStart());
        }
        return new ActiveStateKey(
                controllerKey,
                clipKey,
                activeStateCollection.transitionPoseHash(),
                activeStateCollection.runtimeChannelHash()
        );
    }

    private static <T extends GeoAnimatable> ActiveStateCollection collectActiveStates(
            @Nullable GeoAnimationData animationData,
            ChaosGpuAnimationPayload payload,
            Iterable<? extends AnimationPlaybackController<T>> controllers,
            double animationTick,
            @Nullable AnimationState<T> animationState,
            Function<String, Optional<GeoBone>> boneResolver,
            ChaosGpuGeoMesh mesh,
            @Nullable GpuProceduralPoseLayer proceduralLayer
    ) {
        ArrayList<AnimationPlaybackController<T>> orderedControllers = new ArrayList<>();
        for (AnimationPlaybackController<T> controller : controllers) {
            orderedControllers.add(controller);
        }
        if (orderedControllers.size() > 1) {
            orderedControllers.sort(Comparator.comparingInt(AnimationPlaybackController::getPriority));
        }

        boolean proceduralPoseActive = proceduralLayer != null && !proceduralLayer.isEmpty();
        int boneCount = mesh.getIndexedBones().size();
        int controllerLayerCount = orderedControllers.size() + (proceduralPoseActive ? 1 : 0);
        ArrayList<ControllerState> controllerStates = new ArrayList<>(controllerLayerCount);
        ArrayList<ActiveClipState> states = new ArrayList<>();
        float[] transitionPoseData = new float[controllerLayerCount * boneCount * 12];
        ArrayList<Float> runtimeChannelData = new ArrayList<>();
        for (int controllerIndex = 0; controllerIndex < orderedControllers.size(); controllerIndex++) {
            AnimationPlaybackController<T> controller = orderedControllers.get(controllerIndex);
            int stateStart = states.size();
            double accumulatedAnimationTick = controller.getAccumulatedAnimationTick();
            boolean hasTransitionPose = controller.getTransitionLengthTicks() > 0
                    && !controller.getTransitionBonePoses().isEmpty();
            boolean transitioning = controller.getPreviousAnimation() != null;
            ControllerSample current = animationData == null
                    ? null
                    : sampleRawAnimation(animationData, payload, controller.getCurrentAnimation(),
                            controller.getAnimationStartedTick(), accumulatedAnimationTick);
            ControllerSample previous = hasTransitionPose
                    ? null
                    : (animationData == null
                       ? null
                       : sampleRawAnimation(animationData, payload, controller.getPreviousAnimation(),
                               controller.getPreviousAnimationStartedTick(), accumulatedAnimationTick));
            float transition = (float) controller.getTransitionProgress(animationTick);

            float currentWeight = transitioning
                    ? transition
                    : (current == null ? 0.0f : 1.0f);
            float previousWeight = transitioning
                    ? 1.0f - transition
                    : 0.0f;

            if (current != null && currentWeight > 1.0e-4f) {
                int runtimeBase = appendRuntimeSamples(runtimeChannelData, animationData, payload, current.clipIndex(),
                        current.localTimeSeconds(), animationTick, animationState, controller, boneResolver);
                states.add(new ActiveClipState(current.clipIndex(), current.localTimeSeconds(), currentWeight,
                        runtimeBase));
            }
            if (previous != null && previousWeight > 1.0e-4f) {
                int runtimeBase = appendRuntimeSamples(runtimeChannelData, animationData, payload, previous.clipIndex(),
                        previous.localTimeSeconds(), animationTick, animationState, controller, boneResolver);
                states.add(new ActiveClipState(previous.clipIndex(), previous.localTimeSeconds(), previousWeight,
                        runtimeBase));
            }
            if (hasTransitionPose) {
                accumulateTransitionPose(mesh, controllerIndex, controller, previousWeight, transitionPoseData);
            }
            if (animationData != null && currentWeight > 1.0e-4f && previousWeight > 1.0e-4f) {
                accumulateTransitionBaseFallback(
                        mesh,
                        controllerIndex,
                        animationData,
                        payload,
                        controller,
                        current,
                        currentWeight,
                        previous,
                        previousWeight,
                        hasTransitionPose,
                        transitionPoseData
                );
            }

            controllerStates.add(new ControllerState(stateStart, states.size() - stateStart,
                    blendModeCode(controller.getBlendMode())));
        }

        if (proceduralPoseActive) {
            int controllerIndex = orderedControllers.size();
            accumulateProceduralPose(mesh, controllerIndex, proceduralLayer, transitionPoseData);
            controllerStates.add(new ControllerState(states.size(), 0, blendModeCode(proceduralLayer.blendMode())));
        }

        float[] runtimeChannelArray = toFloatArray(runtimeChannelData);
        return new ActiveStateCollection(
                controllerStates,
                states,
                transitionPoseData,
                runtimeChannelArray,
                sparsePoseHash(transitionPoseData),
                Arrays.hashCode(runtimeChannelArray)
        );
    }

    private static int blendModeCode(AnimationPlaybackController.BlendMode blendMode) {
        return switch (blendMode) {
            case AVERAGE -> 0;
            case OVERRIDE -> 1;
            case ADDITIVE -> 2;
        };
    }

    private static int sparsePoseHash(float[] poseData) {
        int hash = 1;
        for (int i = 0; i < poseData.length; i++) {
            float value = poseData[i];
            if (value != 0.0f) {
                hash = 31 * hash + i;
                hash = 31 * hash + Float.floatToIntBits(value);
            }
        }
        return hash;
    }

    private static void accumulateTransitionPose(ChaosGpuGeoMesh mesh, int controllerIndex,
            AnimationPlaybackController<?> controller, float weight, float[] transitionPoseData) {
        if (weight <= 1.0e-4f) {
            return;
        }

        Map<String, AnimationPlaybackController.TransitionBonePose> poses = controller.getTransitionBonePoses();
        for (int boneIndex = 0; boneIndex < mesh.getIndexedBones().size(); boneIndex++) {
            GeoBone bone = mesh.getIndexedBones().get(boneIndex);
            AnimationPlaybackController.TransitionBonePose pose = poses.get(bone.getName());
            if (pose == null) {
                continue;
            }

            int base = ((controllerIndex * mesh.getIndexedBones().size()) + boneIndex) * 12;
            if (pose.hasPosition()) {
                transitionPoseData[base] += pose.posX() * weight;
                transitionPoseData[base + 1] += pose.posY() * weight;
                transitionPoseData[base + 2] += pose.posZ() * weight;
                transitionPoseData[base + 3] += weight;
            }

            if (pose.hasRotation()) {
                transitionPoseData[base + 4] += pose.rotX() * weight;
                transitionPoseData[base + 5] += pose.rotY() * weight;
                transitionPoseData[base + 6] += pose.rotZ() * weight;
                transitionPoseData[base + 7] += weight;
            }

            if (pose.hasScale()) {
                transitionPoseData[base + 8] += (pose.scaleX() - 1.0f) * weight;
                transitionPoseData[base + 9] += (pose.scaleY() - 1.0f) * weight;
                transitionPoseData[base + 10] += (pose.scaleZ() - 1.0f) * weight;
                transitionPoseData[base + 11] += weight;
            }
        }
    }

    private static void accumulateTransitionBaseFallback(
            ChaosGpuGeoMesh mesh,
            int controllerIndex,
            GeoAnimationData animationData,
            ChaosGpuAnimationPayload payload,
            AnimationPlaybackController<?> controller,
            @Nullable ControllerSample current,
            float currentWeight,
            @Nullable ControllerSample previous,
            float previousWeight,
            boolean hasTransitionPose,
            float[] transitionPoseData
    ) {
        Map<String, AnimationPlaybackController.TransitionBonePose> transitionPoses = hasTransitionPose
                ? controller.getTransitionBonePoses()
                : Map.of();
        for (int boneIndex = 0; boneIndex < mesh.getIndexedBones().size(); boneIndex++) {
            GeoBone bone = mesh.getIndexedBones().get(boneIndex);
            String boneName = bone.getName();

            boolean currentHasPosition = clipHasChannel(animationData, payload, current, boneName,
                    ChannelTarget.POSITION);
            boolean currentHasRotation = clipHasChannel(animationData, payload, current, boneName,
                    ChannelTarget.ROTATION);
            boolean currentHasScale = clipHasChannel(animationData, payload, current, boneName, ChannelTarget.SCALE);

            AnimationPlaybackController.TransitionBonePose transitionPose = transitionPoses.get(boneName);
            boolean previousHasPosition = hasTransitionPose
                    ? transitionPose != null && transitionPose.hasPosition()
                    : clipHasChannel(animationData, payload, previous, boneName, ChannelTarget.POSITION);
            boolean previousHasRotation = hasTransitionPose
                    ? transitionPose != null && transitionPose.hasRotation()
                    : clipHasChannel(animationData, payload, previous, boneName, ChannelTarget.ROTATION);
            boolean previousHasScale = hasTransitionPose
                    ? transitionPose != null && transitionPose.hasScale()
                    : clipHasChannel(animationData, payload, previous, boneName, ChannelTarget.SCALE);

            int base = ((controllerIndex * mesh.getIndexedBones().size()) + boneIndex) * 12;
            if (previousHasPosition && !currentHasPosition) {
                transitionPoseData[base + 3] += currentWeight;
            }
            if (currentHasPosition && !previousHasPosition) {
                transitionPoseData[base + 3] += previousWeight;
            }

            if (previousHasRotation && !currentHasRotation) {
                transitionPoseData[base + 4] += bone.getInitialRotX() * currentWeight;
                transitionPoseData[base + 5] += bone.getInitialRotY() * currentWeight;
                transitionPoseData[base + 6] += bone.getInitialRotZ() * currentWeight;
                transitionPoseData[base + 7] += currentWeight;
            }
            if (currentHasRotation && !previousHasRotation) {
                transitionPoseData[base + 4] += bone.getInitialRotX() * previousWeight;
                transitionPoseData[base + 5] += bone.getInitialRotY() * previousWeight;
                transitionPoseData[base + 6] += bone.getInitialRotZ() * previousWeight;
                transitionPoseData[base + 7] += previousWeight;
            }

            if (previousHasScale && !currentHasScale) {
                transitionPoseData[base + 11] += currentWeight;
            }
            if (currentHasScale && !previousHasScale) {
                transitionPoseData[base + 11] += previousWeight;
            }
        }
    }

    private static boolean clipHasChannel(
            GeoAnimationData animationData,
            ChaosGpuAnimationPayload payload,
            @Nullable ControllerSample sample,
            String boneName,
            ChannelTarget target
    ) {
        if (sample == null) {
            return false;
        }

        GeoAnimationData.AnimationClip clip = animationData.get(payload.runtimeClip(sample.clipIndex()).clipName());
        if (clip == null) {
            return false;
        }

        GeoAnimationData.BoneAnimation boneAnimation = clip.bones().get(boneName);
        if (boneAnimation == null) {
            return false;
        }

        GeoAnimationData.Channel channel = switch (target) {
            case POSITION -> boneAnimation.position();
            case ROTATION -> boneAnimation.rotation();
            case SCALE -> boneAnimation.scale();
        };
        return channel != null && !channel.isEmpty();
    }

    private static void accumulateProceduralPose(ChaosGpuGeoMesh mesh, int controllerIndex,
            GpuProceduralPoseLayer layer, float[] transitionPoseData) {
        float weight = layer.weight();
        if (weight <= 1.0e-4f) {
            return;
        }

        int boneCount = mesh.getIndexedBones().size();
        for (Map.Entry<String, GpuProceduralPoseLayer.BonePose> entry : layer.bones().entrySet()) {
            GpuProceduralPoseLayer.BonePose pose = entry.getValue();
            if (!pose.hasPosition() && !pose.hasRotation() && !pose.hasScale()) {
                continue;
            }
            int boneIndex = mesh.getBoneIndexByName(entry.getKey());
            if (boneIndex < 0) {
                continue;
            }

            int base = ((controllerIndex * boneCount) + boneIndex) * 12;
            if (pose.hasPosition()) {
                transitionPoseData[base] += pose.posX() * weight;
                transitionPoseData[base + 1] += pose.posY() * weight;
                transitionPoseData[base + 2] += pose.posZ() * weight;
                transitionPoseData[base + 3] += weight;
            }
            if (pose.hasRotation()) {
                transitionPoseData[base + 4] += pose.rotX() * weight;
                transitionPoseData[base + 5] += pose.rotY() * weight;
                transitionPoseData[base + 6] += pose.rotZ() * weight;
                transitionPoseData[base + 7] += weight;
            }
            if (pose.hasScale()) {
                transitionPoseData[base + 8] += (pose.scaleX() - 1.0f) * weight;
                transitionPoseData[base + 9] += (pose.scaleY() - 1.0f) * weight;
                transitionPoseData[base + 10] += (pose.scaleZ() - 1.0f) * weight;
                transitionPoseData[base + 11] += weight;
            }
        }
    }

    private static <T extends GeoAnimatable> int appendRuntimeSamples(
            List<Float> runtimeChannelData,
            GeoAnimationData animationData,
            ChaosGpuAnimationPayload payload,
            int clipIndex,
            float localTimeSeconds,
            double animationTick,
            @Nullable AnimationState<T> animationState,
            AnimationPlaybackController<T> controller,
            Function<String, Optional<GeoBone>> boneResolver
    ) {
        ChaosGpuAnimationPayload.ClipRuntime clipRuntime = payload.runtimeClip(clipIndex);
        if (clipRuntime.dynamicChannelCount() <= 0) {
            return -1;
        }

        int base = runtimeChannelData.size() / 4;
        for (ChaosGpuAnimationPayload.DynamicChannel dynamicChannel : clipRuntime.dynamicChannels()) {
            Vector3f sampled = GeoAnimationRuntime.sampleChannelValue(
                    animationData,
                    dynamicChannel.channel(),
                    dynamicChannel.boneName(),
                    localTimeSeconds,
                    animationTick,
                    animationState,
                    controller,
                    boneResolver
            );
            if (sampled == null) {
                runtimeChannelData.add(0.0f);
                runtimeChannelData.add(0.0f);
                runtimeChannelData.add(0.0f);
                runtimeChannelData.add(0.0f);
            } else {
                runtimeChannelData.add(sampled.x);
                runtimeChannelData.add(sampled.y);
                runtimeChannelData.add(sampled.z);
                runtimeChannelData.add(1.0f);
            }
        }
        return base;
    }

    private static @Nullable ControllerSample sampleRawAnimation(
            GeoAnimationData animationData,
            ChaosGpuAnimationPayload payload,
            @Nullable RawAnimation rawAnimation,
            double startedTick,
            double animationTick
    ) {
        if (rawAnimation == null || rawAnimation.isEmpty()) {
            return null;
        }

        double elapsedSeconds = Math.max(0.0d, (animationTick - startedTick) / 20.0d);
        for (RawAnimation.Stage stage : rawAnimation.getStages()) {
            GeoAnimationData.AnimationClip clip = animationData.get(stage.animationName());
            int clipIndex = payload.clipIndex(stage.animationName());
            if (clip == null || clipIndex < 0) {
                continue;
            }

            double length = Math.max(clip.lengthSeconds(), 0.0f);
            if (stage.playbackMode() == RawAnimation.PlaybackMode.LOOP || clip.loop()) {
                double localTime = length <= 0.0d ? elapsedSeconds : elapsedSeconds % length;
                return new ControllerSample(clipIndex, (float) localTime);
            }
            if (elapsedSeconds <= length) {
                return new ControllerSample(clipIndex, (float) elapsedSeconds);
            }

            elapsedSeconds -= length;
            if (stage.playbackMode() == RawAnimation.PlaybackMode.PLAY_AND_HOLD) {
                return new ControllerSample(clipIndex, (float) length);
            }
        }

        return null;
    }

    private static PayloadState createPayloadState(ChaosGpuAnimationPayload payload) {
        TextureBufferHandle clip = createTextureBuffer("ChaosGpuAnimationPoseStorage.clip", payload.clipData(),
                ChaosGpuBufferUsage.STATIC);
        TextureBufferHandle channel = createTextureBuffer("ChaosGpuAnimationPoseStorage.channel", payload.channelData(),
                ChaosGpuBufferUsage.STATIC);
        TextureBufferHandle keyframe = createTextureBuffer("ChaosGpuAnimationPoseStorage.keyframe",
                payload.keyframeData(), ChaosGpuBufferUsage.STATIC);
        return new PayloadState(clip, channel, keyframe);
    }

    private static MeshState createMeshState(ChaosGpuGeoMesh mesh) {
        float[] combined = new float[mesh.getIndexedBones().size() * 16];
        for (int i = 0; i < mesh.getIndexedBones().size(); i++) {
            GeoBone bone = mesh.getIndexedBones().get(i);
            int offset = i * 16;
            combined[offset] = bone.getPosX();
            combined[offset + 1] = bone.getPosY();
            combined[offset + 2] = bone.getPosZ();
            combined[offset + 3] = mesh.getParentIndex(i);
            combined[offset + 4] = bone.getPivotX();
            combined[offset + 5] = bone.getPivotY();
            combined[offset + 6] = bone.getPivotZ();
            combined[offset + 7] = 0.0f;
            combined[offset + 8] = bone.getInitialRotX();
            combined[offset + 9] = bone.getInitialRotY();
            combined[offset + 10] = bone.getInitialRotZ();
            combined[offset + 11] = 0.0f;
            combined[offset + 12] = 1.0f;
            combined[offset + 13] = 1.0f;
            combined[offset + 14] = 1.0f;
            combined[offset + 15] = 0.0f;
        }
        return new MeshState(createTextureBuffer("ChaosGpuAnimationPoseStorage.boneDefinition", combined,
                ChaosGpuBufferUsage.STATIC), mesh.getIndexedBones().size());
    }

    private static PayloadState getOrCreatePayloadState(ChaosGpuAnimationPayload payload) {
        PayloadState state = PAYLOAD_CACHE.get(payload);
        if (state != null) {
            return state;
        }

        state = createPayloadState(payload);
        PAYLOAD_CACHE.put(payload, state);
        return state;
    }

    private static MeshState getOrCreateMeshState(ChaosGpuGeoMesh mesh) {
        MeshState state = MESH_CACHE.get(mesh);
        if (state != null) {
            return state;
        }

        state = createMeshState(mesh);
        MESH_CACHE.put(mesh, state);
        return state;
    }

    private static ActiveStateTextureSet getOrCreateScratchActiveStateTextures() {
        if (scratchActiveStateTextures == null) {
            scratchActiveStateTextures = new ActiveStateTextureSet();
        }

        return scratchActiveStateTextures;
    }

    private static TextureBufferHandle createTextureBuffer(String label, float[] data, ChaosGpuBufferUsage usage) {
        FloatBuffer upload = FLOAT_UPLOAD_BUFFER.get().prepare(textureBufferData(data, data.length));
        ChaosGpuBuffer buffer = ChaosGpu.executor().createBuffer(label, (long) upload.remaining() * Float.BYTES, usage);
        ChaosGpu.executor().writeBuffer(buffer, 0L, upload);
        ChaosGpuTexture texture = ChaosGpu.executor().createTextureBuffer(label, buffer,
                ChaosGpuTextureBufferFormat.RGBA32F);
        ChaosGpu.executor().checkErrors("ChaosGpuAnimationPoseStorage.createTextureBuffer." + label);
        return new TextureBufferHandle(buffer, texture);
    }

    private static void uploadTextureBuffer(ChaosGpuBuffer buffer, ChaosGpuTexture texture, float[] data, int length) {
        FloatBuffer upload = FLOAT_UPLOAD_BUFFER.get().prepare(textureBufferData(data, length));
        ChaosGpu.executor().resizeBuffer(buffer, (long) upload.remaining() * Float.BYTES, 0L);
        ChaosGpu.executor().writeBuffer(buffer, 0L, upload);
        ChaosGpu.executor().retargetTextureBuffer(texture, buffer, ChaosGpuTextureBufferFormat.RGBA32F);
        ChaosGpu.executor().checkErrors("ChaosGpuAnimationPoseStorage.uploadTextureBuffer");
    }

    private static float[] textureBufferData(float[] data, int length) {
        if (length <= 0) {
            return EMPTY_TEXTURE_BUFFER_UPLOAD;
        }
        if (length == data.length) {
            return data;
        }
        return Arrays.copyOf(data, length);
    }

    private static boolean ensureComputeProgram() {
        if (computeProgram != null) {
            return true;
        }

        ChaosGpuPipeline pipeline = ChaosGpu.executor().createPipeline(ChaosGpuPipelineDescriptor.compute(
                "ChaosGpuAnimationPoseStorage.compute",
                ChaosGpuShaderSource.resource(COMPUTE_SHADER)
        ));
        computeProgram = pipeline;
        computeClipSamplerLocation = pipeline.uniform("ClipSampler");
        computeChannelSamplerLocation = pipeline.uniform("ChannelSampler");
        computeKeyframeSamplerLocation = pipeline.uniform("KeyframeSampler");
        computeBoneDefinitionSamplerLocation = pipeline.uniform("BoneDefinitionSampler");
        computeActiveStateSamplerLocation = pipeline.uniform("ActiveStateSampler");
        computeTransitionPoseSamplerLocation = pipeline.uniform("TransitionPoseSampler");
        computeRuntimeChannelSamplerLocation = pipeline.uniform("RuntimeChannelSampler");
        computeControllerStateSamplerLocation = pipeline.uniform("ControllerStateSampler");
        computeBoneCountLocation = pipeline.uniform("BoneCount");
        computeRequestCountLocation = pipeline.uniform("RequestCount");
        computeActiveStateStrideLocation = pipeline.uniform("ActiveStateStride");
        computeControllerStateStrideLocation = pipeline.uniform("ControllerStateStride");
        computeTransitionPoseStrideLocation = pipeline.uniform("TransitionPoseStride");
        computeRuntimeChannelStrideLocation = pipeline.uniform("RuntimeChannelStride");
        ChaosGpu.executor().checkErrors("ChaosGpuAnimationPoseStorage.ensureComputeProgram.uniforms");
        return true;
    }

    private static boolean ensureTransformFeedbackProgram() {
        if (transformFeedbackProgram != null) {
            return true;
        }

        ChaosGpuPipeline pipeline = ChaosGpu.executor().createPipeline(ChaosGpuPipelineDescriptor.draw(
                "ChaosGpuAnimationPoseStorage.transformFeedback",
                ChaosGpuShaderSource.resource(TRANSFORM_FEEDBACK_SHADER),
                ChaosGpuShaderSource.resource(TRANSFORM_FEEDBACK_FRAGMENT_SHADER)
        ).feedback("TfPose0", "TfPose1", "TfPose2", "TfPose3"));
        transformFeedbackProgram = pipeline;
        tfClipSamplerLocation = pipeline.uniform("ClipSampler");
        tfChannelSamplerLocation = pipeline.uniform("ChannelSampler");
        tfKeyframeSamplerLocation = pipeline.uniform("KeyframeSampler");
        tfBoneDefinitionSamplerLocation = pipeline.uniform("BoneDefinitionSampler");
        tfActiveStateSamplerLocation = pipeline.uniform("ActiveStateSampler");
        tfTransitionPoseSamplerLocation = pipeline.uniform("TransitionPoseSampler");
        tfRuntimeChannelSamplerLocation = pipeline.uniform("RuntimeChannelSampler");
        tfControllerStateSamplerLocation = pipeline.uniform("ControllerStateSampler");
        tfBoneCountLocation = pipeline.uniform("BoneCount");
        tfControllerStateCountLocation = pipeline.uniform("ControllerStateCount");
        ChaosGpu.executor().checkErrors("ChaosGpuAnimationPoseStorage.ensureTransformFeedbackProgram.uniforms");
        return true;
    }

    private static void ensureTransformFeedbackWritesVisible() {
        if (ChaosGpu.executor().supports(ChaosGpuFeature.MEMORY_BARRIER)) {
            ChaosGpu.executor().barrier(ChaosGpuBarrier.TRANSFORM_FEEDBACK | ChaosGpuBarrier.TEXTURE_FETCH
                    | ChaosGpuBarrier.BUFFER_UPDATE);
            ChaosGpu.executor()
                    .checkErrors("ChaosGpuAnimationPoseStorage.ensureTransformFeedbackWritesVisible.barrier");
            return;
        }
        ChaosGpu.executor().finish();
        ChaosGpu.executor().checkErrors("ChaosGpuAnimationPoseStorage.ensureTransformFeedbackWritesVisible.finish");
    }

    private static void bindInternalSamplers(ChaosGpuPass pass, PayloadState payloadState, MeshState meshState,
            ActiveStateTextureSet stateTextures) {
        pass.bind(BINDINGS.clear()
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_CLIPS, payloadState.clipTextureId)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_CHANNELS, payloadState.channelTextureId)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_KEYFRAMES, payloadState.keyframeTextureId)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_BONE_DEFINITIONS, meshState.definitionTextureId)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_ACTIVE_STATE, stateTextures.activeStateTextureId)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_TRANSITION_POSE, stateTextures.transitionPoseTextureId)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_RUNTIME_CHANNELS, stateTextures.runtimeChannelTextureId)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_CONTROLLER_STATE, stateTextures.controllerStateTextureId));
    }

    private static void unbindInternalSamplers(ChaosGpuPass pass) {
        pass.bind(BINDINGS.clear()
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_CLIPS, null)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_CHANNELS, null)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_KEYFRAMES, null)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_BONE_DEFINITIONS, null)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_ACTIVE_STATE, null)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_TRANSITION_POSE, null)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_RUNTIME_CHANNELS, null)
                .textureBuffer(ChaosGpuLayout.UNIT_ANIMATION_CONTROLLER_STATE, null));
    }

    private static float[] toFloatArray(List<Float> values) {
        float[] array = new float[values.size()];
        for (int i = 0; i < values.size(); i++) {
            array[i] = values.get(i);
        }
        return array;
    }

    private enum BackendMode {
        COMPUTE,
        TRANSFORM_FEEDBACK,
        NONE
    }

    private enum ChannelTarget {
        POSITION,
        ROTATION,
        SCALE
    }

    private record ControllerSample(int clipIndex, float localTimeSeconds) {
    }

    private record ControllerState(float stateStart, float stateCount, float blendMode) {
    }

    private record ActiveClipState(float clipIndex, float localTimeSeconds, float weight, float runtimeSampleStart) {
    }

    private static final class AnimationPoseKey {
        private final BackendMode backendMode;
        private final ChaosGpuAnimationPayload payload;
        private final Object activeStateKey;
        private final int hashCode;

        private AnimationPoseKey(BackendMode backendMode, ChaosGpuAnimationPayload payload, Object activeStateKey) {
            this.backendMode = backendMode;
            this.payload = payload;
            this.activeStateKey = activeStateKey;
            int result = backendMode.ordinal();
            result = 31 * result + System.identityHashCode(payload);
            result = 31 * result + activeStateKey.hashCode();
            this.hashCode = result;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof AnimationPoseKey key)) {
                return false;
            }
            return this.backendMode == key.backendMode
                    && this.payload == key.payload
                    && this.activeStateKey.equals(key.activeStateKey);
        }

        @Override
        public int hashCode() {
            return this.hashCode;
        }
    }

    private static final class ActiveStateKey {
        private final int[] controllerKey;
        private final int[] clipKey;
        private final int transitionPoseHash;
        private final int runtimeChannelHash;
        private final int hashCode;

        private ActiveStateKey(int[] controllerKey, int[] clipKey, int transitionPoseHash, int runtimeChannelHash) {
            this.controllerKey = controllerKey;
            this.clipKey = clipKey;
            this.transitionPoseHash = transitionPoseHash;
            this.runtimeChannelHash = runtimeChannelHash;
            int result = Arrays.hashCode(controllerKey);
            result = 31 * result + Arrays.hashCode(clipKey);
            result = 31 * result + transitionPoseHash;
            result = 31 * result + runtimeChannelHash;
            this.hashCode = result;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof ActiveStateKey key)) {
                return false;
            }
            return this.transitionPoseHash == key.transitionPoseHash
                    && this.runtimeChannelHash == key.runtimeChannelHash
                    && Arrays.equals(this.controllerKey, key.controllerKey)
                    && Arrays.equals(this.clipKey, key.clipKey);
        }

        @Override
        public int hashCode() {
            return this.hashCode;
        }
    }

    private record ActiveStateCollection(
            List<ControllerState> controllerStates,
            List<ActiveClipState> clipStates,
            float[] transitionPoseData,
            float[] runtimeChannelData,
            int transitionPoseHash,
            int runtimeChannelHash
    ) {
        private boolean hasTransitionPoseData() {
            if (this.transitionPoseData.length == 0) {
                return false;
            }
            for (float value : this.transitionPoseData) {
                if (Math.abs(value) > 1.0e-6f) {
                    return true;
                }
            }
            return false;
        }
    }

    private static final class PayloadState implements AutoCloseable {
        private final ChaosGpuBuffer clipBufferId;
        private final ChaosGpuTexture clipTextureId;
        private final ChaosGpuBuffer channelBufferId;
        private final ChaosGpuTexture channelTextureId;
        private final ChaosGpuBuffer keyframeBufferId;
        private final ChaosGpuTexture keyframeTextureId;

        private PayloadState(TextureBufferHandle clip, TextureBufferHandle channel, TextureBufferHandle keyframe) {
            this.clipBufferId = clip.bufferId();
            this.clipTextureId = clip.textureId();
            this.channelBufferId = channel.bufferId();
            this.channelTextureId = channel.textureId();
            this.keyframeBufferId = keyframe.bufferId();
            this.keyframeTextureId = keyframe.textureId();
        }

        @Override
        public void close() {
            this.clipBufferId.close();
            this.clipTextureId.close();
            this.channelBufferId.close();
            this.channelTextureId.close();
            this.keyframeBufferId.close();
            this.keyframeTextureId.close();
        }
    }

    private static final class MeshState implements AutoCloseable {
        private final ChaosGpuBuffer definitionBufferId;
        private final ChaosGpuTexture definitionTextureId;
        private final ChaosGpuVertexInput vertexArrayId;
        private final ArrayDeque<CachedPose> availablePoses = new ArrayDeque<>();
        private final Map<Object, CachedPose> cache = new HashMap<>();
        private final ArrayDeque<Object> cacheOrder = new ArrayDeque<>();
        private final Map<Object, OwnedPose> ownedUploadedCache = new HashMap<>();
        private final ArrayDeque<Object> ownedUploadedOrder = new ArrayDeque<>();

        private MeshState(TextureBufferHandle definition, int boneCount) {
            this.definitionBufferId = definition.bufferId();
            this.definitionTextureId = definition.textureId();
            this.vertexArrayId = ChaosGpu.executor()
                    .createVertexInput(ChaosGpuVertexInputDescriptor.create("ChaosGpuAnimationPoseStorage.MeshState"));
            for (int i = 0; i < MAX_CACHED_POSES_PER_STATE; i++) {
                this.availablePoses.addLast(createPose(boneCount));
            }
        }

        private CachedPose acquirePose(Object cacheKey, int boneCount) {
            int frameId = ChaosBlockEntityRenderFrameClock.frameId();
            CachedPose existing = this.cache.get(cacheKey);
            if (existing != null) {
                existing.markUsed(frameId);
                this.cacheOrder.remove(cacheKey);
                this.cacheOrder.addLast(cacheKey);
                return existing;
            }

            CachedPose pose = this.availablePoses.pollFirst();
            if (pose == null) {
                pose = this.evictIdleCachedPose(frameId);
            }
            if (pose == null) {
                pose = this.createPose(boneCount);
            }

            pose.markUsed(frameId);
            this.cache.put(cacheKey, pose);
            this.cacheOrder.addLast(cacheKey);
            return pose;
        }

        private @Nullable CachedPose evictIdleCachedPose(int frameId) {
            for (Iterator<Object> iterator = this.cacheOrder.iterator(); iterator.hasNext(); ) {
                Object cacheKey = iterator.next();
                CachedPose candidate = this.cache.get(cacheKey);
                if (candidate == null) {
                    iterator.remove();
                    continue;
                }
                if (candidate.lastUsedFrame() == frameId) {
                    continue;
                }

                iterator.remove();
                this.cache.remove(cacheKey);
                ChaosGpuBoneResolveDispatcher.invalidateLocalPose(candidate.handle(), candidate.textureId());
                candidate.refreshHandle();
                return candidate;
            }
            return null;
        }

        private OwnedPose acquireOwnedUploadedPose(Object ownerKey, int boneCount) {
            int frameId = ChaosBlockEntityRenderFrameClock.frameId();
            OwnedPose existing = this.ownedUploadedCache.get(ownerKey);
            if (existing != null) {
                existing.markUsed(frameId);
                this.ownedUploadedOrder.remove(ownerKey);
                this.ownedUploadedOrder.addLast(ownerKey);
                return existing;
            }

            CachedPose pose = this.availablePoses.pollFirst();
            if (pose == null) {
                pose = this.evictIdleOwnedPose(frameId);
            }
            if (pose == null) {
                pose = this.createPose(boneCount);
            }

            OwnedPose ownedPose = new OwnedPose(pose);
            ownedPose.markUsed(frameId);
            this.ownedUploadedCache.put(ownerKey, ownedPose);
            this.ownedUploadedOrder.addLast(ownerKey);
            return ownedPose;
        }

        private @Nullable CachedPose evictIdleOwnedPose(int frameId) {
            for (Iterator<Object> iterator = this.ownedUploadedOrder.iterator(); iterator.hasNext(); ) {
                Object ownerKey = iterator.next();
                OwnedPose candidate = this.ownedUploadedCache.get(ownerKey);
                if (candidate == null) {
                    iterator.remove();
                    continue;
                }
                if (candidate.lastUsedFrame() == frameId) {
                    continue;
                }

                iterator.remove();
                this.ownedUploadedCache.remove(ownerKey);
                ChaosGpuBoneResolveDispatcher.invalidateLocalPose(candidate.pose().handle(),
                        candidate.pose().textureId());
                candidate.pose().refreshHandle();
                candidate.clearPoseKey();
                return candidate.pose();
            }
            return null;
        }

        private @Nullable CachedPose cachedPose(Object cacheKey) {
            CachedPose pose = this.cache.get(cacheKey);
            if (pose != null) {
                pose.markUsed(ChaosBlockEntityRenderFrameClock.frameId());
                this.cacheOrder.remove(cacheKey);
                this.cacheOrder.addLast(cacheKey);
            }
            return pose;
        }

        private CachedPose createPose(int boneCount) {
            long byteSize = (long) boneCount * 16L * Float.BYTES;
            ChaosGpuBuffer buffer = ChaosGpu.executor().createBuffer("ChaosGpuAnimationPoseStorage.pose", byteSize,
                    ChaosGpuBufferUsage.DYNAMIC);
            ChaosGpuTexture texture = ChaosGpu.executor().createTextureBuffer("ChaosGpuAnimationPoseStorage.pose",
                    buffer, ChaosGpuTextureBufferFormat.RGBA32F);
            ChaosGpu.executor().checkErrors("ChaosGpuAnimationPoseStorage.MeshState.createPose");
            return new CachedPose(buffer, texture);
        }

        @Override
        public void close() {
            this.definitionBufferId.close();
            this.definitionTextureId.close();
            this.vertexArrayId.close();
            for (CachedPose pose : this.cache.values()) {
                pose.close();
            }
            for (OwnedPose pose : this.ownedUploadedCache.values()) {
                pose.pose().close();
            }
            this.cache.clear();
            this.cacheOrder.clear();
            this.ownedUploadedCache.clear();
            this.ownedUploadedOrder.clear();
        }
    }

    private static final class OwnedPose {
        private final CachedPose pose;
        private Object poseKey;
        private int lastUsedFrame;

        private OwnedPose(CachedPose pose) {
            this.pose = pose;
        }

        private void markUsed(int frameId) {
            this.lastUsedFrame = frameId;
        }

        private int lastUsedFrame() {
            return this.lastUsedFrame;
        }

        private CachedPose pose() {
            return this.pose;
        }

        private boolean matches(Object poseKey) {
            return this.poseKey != null && this.poseKey.equals(poseKey);
        }

        private void updatePoseKey(Object poseKey) {
            this.poseKey = poseKey;
        }

        private void clearPoseKey() {
            this.poseKey = null;
        }
    }

    private record UploadedPoseCacheKey(Object poseCacheKey) {
    }

    private enum RestPoseCacheKey {
        INSTANCE
    }

    private static final class CachedPose implements AutoCloseable {
        private final ChaosGpuBuffer bufferId;
        private final ChaosGpuTexture textureId;
        private LocalPoseHandle handle;
        private int lastUsedFrame;

        private CachedPose(ChaosGpuBuffer bufferId, ChaosGpuTexture textureId) {
            this.bufferId = bufferId;
            this.textureId = textureId;
            this.handle = new LocalPoseHandle(bufferId, textureId);
        }

        private ChaosGpuBuffer bufferId() {
            return this.bufferId;
        }

        private ChaosGpuTexture textureId() {
            return this.textureId;
        }

        private LocalPoseHandle handle() {
            return this.handle;
        }

        private void refreshHandle() {
            this.handle = new LocalPoseHandle(this.bufferId, this.textureId);
        }

        private void markUsed(int frameId) {
            this.lastUsedFrame = frameId;
        }

        private int lastUsedFrame() {
            return this.lastUsedFrame;
        }

        @Override
        public void close() {
            this.bufferId.close();
            this.textureId.close();
        }
    }

    private record TextureBufferHandle(ChaosGpuBuffer bufferId, ChaosGpuTexture textureId) {
    }

    private static final class BatchGroupState implements AutoCloseable {
        private final ActiveStateTextureSet stateTextures = new ActiveStateTextureSet();
        private ChaosGpuBuffer requestBufferId;

        private ActiveStateTextureSet stateTextures() {
            return this.stateTextures;
        }

        private ChaosGpuBuffer requestBufferId() {
            return this.requestBufferId;
        }

        private void uploadStates(
                float[] activeStateData,
                float[] controllerStateData,
                float[] transitionPoseData,
                float[] runtimeChannelData,
                int[] requestData) {
            this.stateTextures.uploadActiveState(activeStateData, activeStateData.length, ++batchUploadTag);
            this.stateTextures.uploadControllerStates(controllerStateData, controllerStateData.length,
                    ++batchUploadTag);
            this.stateTextures.uploadTransitionPose(transitionPoseData, ++batchUploadTag);
            this.stateTextures.uploadRuntimeChannels(runtimeChannelData, ++batchUploadTag);

            IntBuffer buffer = REQUEST_UPLOAD_BUFFER.get().prepare(requestData);
            long bytes = (long) buffer.remaining() * Integer.BYTES;
            if (this.requestBufferId == null) {
                this.requestBufferId = ChaosGpu.executor().createBuffer("ChaosGpuAnimationPoseStorage.request", bytes,
                        ChaosGpuBufferUsage.DYNAMIC);
            } else {
                ChaosGpu.executor().resizeBuffer(this.requestBufferId, bytes, 0L);
            }
            ChaosGpu.executor().writeBuffer(this.requestBufferId, 0L, buffer);
            ChaosGpu.executor().checkErrors("ChaosGpuAnimationPoseStorage.BatchGroupState.uploadStates");
        }

        @Override
        public void close() {
            this.stateTextures.close();
            if (this.requestBufferId != null) {
                this.requestBufferId.close();
                this.requestBufferId = null;
            }
        }
    }

    private static final class RequestUploadBuffer {
        private IntBuffer buffer = MemoryUtil.memAllocInt(16);

        private IntBuffer prepare(int[] source) {
            if (this.buffer.capacity() < source.length) {
                MemoryUtil.memFree(this.buffer);
                this.buffer = MemoryUtil.memAllocInt(source.length);
            }
            this.buffer.clear();
            this.buffer.put(source);
            this.buffer.flip();
            return this.buffer;
        }
    }

    private static final class ActiveStateTextureSet implements AutoCloseable {
        private final ChaosGpuBuffer activeStateBufferId;
        private final ChaosGpuTexture activeStateTextureId;
        private final ChaosGpuBuffer transitionPoseBufferId;
        private final ChaosGpuTexture transitionPoseTextureId;
        private final ChaosGpuBuffer runtimeChannelBufferId;
        private final ChaosGpuTexture runtimeChannelTextureId;
        private final ChaosGpuBuffer controllerStateBufferId;
        private final ChaosGpuTexture controllerStateTextureId;
        private float[] activeStateScratch = new float[16];
        private float[] controllerStateScratch = new float[16];
        private int lastActiveStateHash = Integer.MIN_VALUE;
        private int lastActiveStateLength = -1;
        private int lastTransitionPoseHash = Integer.MIN_VALUE;
        private int lastTransitionPoseLength = -1;
        private int lastRuntimeChannelHash = Integer.MIN_VALUE;
        private int lastRuntimeChannelLength = -1;
        private int lastControllerStateHash = Integer.MIN_VALUE;
        private int lastControllerStateLength = -1;

        private ActiveStateTextureSet() {
            TextureBufferHandle activeState = createTextureBuffer("ChaosGpuAnimationPoseStorage.activeState",
                    EMPTY_TEXTURE_BUFFER_UPLOAD, ChaosGpuBufferUsage.DYNAMIC);
            this.activeStateBufferId = activeState.bufferId();
            this.activeStateTextureId = activeState.textureId();
            TextureBufferHandle transitionPose = createTextureBuffer("ChaosGpuAnimationPoseStorage.transitionPose",
                    EMPTY_TEXTURE_BUFFER_UPLOAD, ChaosGpuBufferUsage.DYNAMIC);
            this.transitionPoseBufferId = transitionPose.bufferId();
            this.transitionPoseTextureId = transitionPose.textureId();
            TextureBufferHandle runtimeChannel = createTextureBuffer("ChaosGpuAnimationPoseStorage.runtimeChannel",
                    EMPTY_TEXTURE_BUFFER_UPLOAD, ChaosGpuBufferUsage.DYNAMIC);
            this.runtimeChannelBufferId = runtimeChannel.bufferId();
            this.runtimeChannelTextureId = runtimeChannel.textureId();
            TextureBufferHandle controllerState = createTextureBuffer("ChaosGpuAnimationPoseStorage.controllerState",
                    EMPTY_TEXTURE_BUFFER_UPLOAD, ChaosGpuBufferUsage.DYNAMIC);
            this.controllerStateBufferId = controllerState.bufferId();
            this.controllerStateTextureId = controllerState.textureId();
        }

        private float[] prepareActiveStateBuffer(int requiredLength) {
            if (this.activeStateScratch.length < requiredLength) {
                this.activeStateScratch = new float[requiredLength];
            }
            return this.activeStateScratch;
        }

        private float[] prepareControllerStateBuffer(int requiredLength) {
            if (this.controllerStateScratch.length < requiredLength) {
                this.controllerStateScratch = new float[requiredLength];
            }
            return this.controllerStateScratch;
        }

        private void uploadActiveState(float[] data, int length, int hash) {
            if (this.lastActiveStateHash == hash && this.lastActiveStateLength == length) {
                return;
            }
            uploadTextureBuffer(this.activeStateBufferId, this.activeStateTextureId, data, length);
            this.lastActiveStateHash = hash;
            this.lastActiveStateLength = length;
        }

        private void uploadTransitionPose(float[] data, int hash) {
            if (this.lastTransitionPoseHash == hash && this.lastTransitionPoseLength == data.length) {
                return;
            }
            uploadTextureBuffer(this.transitionPoseBufferId, this.transitionPoseTextureId, data, data.length);
            this.lastTransitionPoseHash = hash;
            this.lastTransitionPoseLength = data.length;
        }

        private void uploadRuntimeChannels(float[] data, int hash) {
            if (this.lastRuntimeChannelHash == hash && this.lastRuntimeChannelLength == data.length) {
                return;
            }
            uploadTextureBuffer(this.runtimeChannelBufferId, this.runtimeChannelTextureId, data, data.length);
            this.lastRuntimeChannelHash = hash;
            this.lastRuntimeChannelLength = data.length;
        }

        private void uploadControllerStates(float[] data, int length, int hash) {
            if (this.lastControllerStateHash == hash && this.lastControllerStateLength == length) {
                return;
            }
            uploadTextureBuffer(this.controllerStateBufferId, this.controllerStateTextureId, data, length);
            this.lastControllerStateHash = hash;
            this.lastControllerStateLength = length;
        }

        @Override
        public void close() {
            this.activeStateBufferId.close();
            this.activeStateTextureId.close();
            this.transitionPoseBufferId.close();
            this.transitionPoseTextureId.close();
            this.runtimeChannelBufferId.close();
            this.runtimeChannelTextureId.close();
            this.controllerStateBufferId.close();
            this.controllerStateTextureId.close();
        }
    }

    private static void uploadLocalPoseData(ChaosGpuBuffer bufferId, float[] localPoseData) {
        FloatBuffer upload = FLOAT_UPLOAD_BUFFER.get().prepare(localPoseData);
        ChaosGpu.executor().writeBuffer(bufferId, 0L, upload);
        ChaosGpu.executor().checkErrors("ChaosGpuAnimationPoseStorage.uploadLocalPoseData");
    }

    private static void uploadRestPoseData(ChaosGpuGeoMesh mesh, ChaosGpuBuffer bufferId) {
        float[] poseData = new float[mesh.getIndexedBones().size() * 16];
        for (int boneIndex = 0; boneIndex < mesh.getIndexedBones().size(); boneIndex++) {
            GeoBone bone = mesh.getIndexedBones().get(boneIndex);
            int offset = boneIndex * 16;
            poseData[offset] = bone.getPosX();
            poseData[offset + 1] = bone.getPosY();
            poseData[offset + 2] = bone.getPosZ();
            poseData[offset + 3] = mesh.getParentIndex(boneIndex);
            poseData[offset + 4] = bone.getPivotX();
            poseData[offset + 5] = bone.getPivotY();
            poseData[offset + 6] = bone.getPivotZ();
            poseData[offset + 8] = bone.getRotX();
            poseData[offset + 9] = bone.getRotY();
            poseData[offset + 10] = bone.getRotZ();
            poseData[offset + 12] = bone.getScaleX();
            poseData[offset + 13] = bone.getScaleY();
            poseData[offset + 14] = bone.getScaleZ();
        }
        uploadLocalPoseData(bufferId, poseData);
    }

    private static final class UploadBuffer {
        private FloatBuffer buffer = MemoryUtil.memAllocFloat(16);

        private FloatBuffer prepare(float[] source) {
            if (this.buffer.capacity() < source.length) {
                MemoryUtil.memFree(this.buffer);
                this.buffer = MemoryUtil.memAllocFloat(source.length);
            }
            this.buffer.clear();
            this.buffer.put(source);
            this.buffer.flip();
            return this.buffer;
        }
    }
}
