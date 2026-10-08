package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBarrier;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.api.render.ChaosModelRenderSettings;
import dev.elifian.chaoslib.common.api.render.ChaosRetainedRenderSettings;
import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffects;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuShaderSources;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@ClientOnly
public abstract class ChaosEngineRetainedScene implements AutoCloseable {
    private static final int PHASE_SINGLE = 0;
    private static final int PHASE_FIRST = 1;
    private static final int PHASE_SECOND = 2;
    private static final int CULL_BARRIERS = ChaosGpuBarrier.SHADER_STORAGE | ChaosGpuBarrier.COMMAND
            | ChaosGpuBarrier.VERTEX_ATTRIB | ChaosGpuBarrier.TEXTURE_FETCH;
    private static final ChaosGpuRenderState CULL_STATE = ChaosGpuRenderState.create().cull();
    private static final ChaosGpuRenderState DEPTH_PREPASS_STATE = ChaosGpuRenderState.create()
            .colorWrite(false).depthWrite(true).polygonOffset(1.0f, 1.0f);
    private static final ChaosGpuRenderState DEPTH_PREPASS_RESTORE_STATE = ChaosGpuRenderState.create()
            .polygonOffset(0.0f, 0.0f).colorWrite(true);


    private final int initialArenaVertices;
    private final int poseBankInitialCapacity;
    private ChaosEnginePoseBank poseBank;
    private @Nullable ChaosEngineMeshArena arena;

    private final List<DrawSlot> slots = new ArrayList<>();
    private final Map<ModelKey, Integer> slotsByModel = new HashMap<>();
    private final List<DrawRun> drawRuns = new ArrayList<>();

    private final ChaosGpuPipeline cullProgram;
    private final CullUniforms cullUniforms;
    private final ChaosEngineSectionVisibility sectionVisibility = new ChaosEngineSectionVisibility();
    private @Nullable ChaosEngineHiZ hiZ;
    private final String drawVertexSource;
    private final String drawFragmentSource;
    private final DrawProgram baseProgram;
    private final Map<ChaosShaderEffect, DrawProgram> effectPrograms = new IdentityHashMap<>();

    private final ChaosGpuBindings bindings = new ChaosGpuBindings();

    private ChaosGpuBuffer commandBufferId;
    private ByteBuffer commandMirror;
    private ChaosGpuBuffer visibleBufferId;
    private int visibleCapacity;
    private ChaosGpuBuffer historyBufferId;
    private int historyCapacity;
    private boolean layoutDirty = true;
    private int liveInstanceCount;
    private int drawFrame;

    private final FloatBuffer planeScratch = MemoryUtil.memAllocFloat(24);
    private final Matrix4f combinedMatrix = new Matrix4f();
    private final Matrix4f viewMatrixScratch = new Matrix4f();
    private final Vector4f planeScratchVector = new Vector4f();

    protected ChaosEngineRetainedScene(
            int initialInstanceCapacity,
            int initialArenaVertices,
            int poseBankInitialCapacity,
            String cullShader,
            String drawVertexShader,
            String drawFragmentShader
    ) {
        this.initialArenaVertices = initialArenaVertices;
        this.poseBankInitialCapacity = poseBankInitialCapacity;
        this.poseBank = new ChaosEnginePoseBank(poseBankInitialCapacity);

        this.visibleCapacity = Math.max(256, initialInstanceCapacity);
        this.visibleBufferId = ChaosGpu.executor().createBuffer("ChaosEngineRetainedScene.visible",
                (long) this.visibleCapacity * Integer.BYTES, ChaosGpuBufferUsage.DYNAMIC);

        this.commandMirror = MemoryUtil.memAlloc(16 * ChaosGpuLayout.INDIRECT_COMMAND_BYTES).order(ByteOrder.nativeOrder());
        this.commandBufferId = ChaosGpu.executor().createBuffer("ChaosEngineRetainedScene.commands",
                (long) 16 * ChaosGpuLayout.INDIRECT_COMMAND_BYTES, ChaosGpuBufferUsage.DYNAMIC);

        this.cullProgram = ChaosGpu.executor().createPipeline(
                ChaosGpuPipelineDescriptor.compute(cullShader, ChaosGpuShaderSource.resource(cullShader)));
        this.cullUniforms = new CullUniforms(this.cullProgram);
        this.drawVertexSource = ChaosGpuShaderSources.load(drawVertexShader);
        this.drawFragmentSource = ChaosGpuShaderSources.load(drawFragmentShader);
        this.baseProgram = new DrawProgram(createDrawPipeline(
                spliceEffect(this.drawVertexSource, VERTEX_HOOK_STUB),
                spliceEffect(this.drawFragmentSource, FRAGMENT_HOOK_STUB),
                drawVertexShader + " + " + drawFragmentShader), null);
        for (ChaosShaderEffect effect : ChaosShaderEffects.all()) {
            programFor(effect);
        }
        if (this.cullUniforms.hiZEnabled != -1) {
            this.hiZ = new ChaosEngineHiZ();
        }
    }

    private static ChaosGpuPipeline createDrawPipeline(String vertexSource, String fragmentSource, String label) {
        return ChaosGpu.executor().createPipeline(ChaosGpuPipelineDescriptor.draw(label,
                ChaosGpuShaderSource.inline(label, vertexSource), ChaosGpuShaderSource.inline(label, fragmentSource)));
    }
    private static final String EFFECT_HOOK_MARKER = "// @chaos_effect_hook";
    private static final String VERTEX_HOOK_STUB =
            "void chaosEffectVertex(inout ChaosEffectVertex v, vec4 params, float time) {}";
    private static final String FRAGMENT_HOOK_STUB =
            "void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time) {}";

    private static String spliceEffect(String source, String hook) {
        int marker = source.indexOf(EFFECT_HOOK_MARKER);
        if (marker < 0) {
            throw new IllegalStateException("Engine draw shader lacks " + EFFECT_HOOK_MARKER);
        }
        return source.substring(0, marker) + hook + source.substring(marker + EFFECT_HOOK_MARKER.length());
    }

    private DrawProgram programFor(@Nullable ChaosShaderEffect effect) {
        if (effect == null) {
            return this.baseProgram;
        }
        DrawProgram existing = this.effectPrograms.get(effect);
        if (existing != null) {
            return existing;
        }
        DrawProgram created;
        try {
            String vertex = effect.vertexSource();
            String fragment = effect.fragmentSource();
            created = new DrawProgram(createDrawPipeline(
                    spliceEffect(this.drawVertexSource, vertex == null ? VERTEX_HOOK_STUB : vertex),
                    spliceEffect(this.drawFragmentSource, fragment == null ? FRAGMENT_HOOK_STUB : fragment),
                    "shader effect " + effect.id()), effect.maskTexture());
        } catch (IllegalStateException exception) {
            ChaosLib.LOGGER.error("ChaosEngine shader effect {} failed to compile; drawing without it",
                    effect.id(), exception);
            created = this.baseProgram;
        }
        this.effectPrograms.put(effect, created);
        return created;
    }

    protected abstract ChaosEngineInstanceStorage storage();

    protected boolean usesSectionVisibility() {
        return true;
    }


    protected void markOccupiedSections(ChaosEngineSectionVisibility visibility) {
    }

    protected boolean tryDrawShaderPack(
            ChaosGpuRenderPass pass,
            ChaosWorldRenderContext context,
            Matrix4f modelView,
            ChaosEngineMeshArena boundArena,
            int cameraBlockX,
            int cameraBlockY,
            int cameraBlockZ,
            float cameraFracX,
            float cameraFracY,
            float cameraFracZ
    ) {
        return false;
    }

    protected void onVisibleBufferResized(ChaosGpuBuffer newVisibleBufferId) {
    }

    protected void onPoseBankReplaced(ChaosGpuBuffer newPoseBufferId) {
    }

    protected final ChaosEnginePoseBank poseBank() {
        return this.poseBank;
    }

    protected final ChaosGpuBuffer visibleBufferId() {
        return this.visibleBufferId;
    }

    protected final ChaosEngineMeshArena requireArena() {
        return Objects.requireNonNull(this.arena, "engine mesh arena");
    }

    protected final List<DrawRun> drawRuns() {
        return this.drawRuns;
    }

    protected final int baseInstanceOf(int drawSlot, int lane) {
        DrawSlot slot = this.slots.get(drawSlot);
        return slot.baseInstance + lane * slot.instanceCount;
    }

    protected final long commandOffset(int drawSlot, int lane) {
        return (long) (drawSlot * ChaosGpuLayout.MESH_LANES + lane) * ChaosGpuLayout.INDIRECT_COMMAND_BYTES;
    }

    public final int getLiveInstanceCount() {
        return this.liveInstanceCount;
    }

    public final int getDrawSlotCount() {
        return this.slots.size();
    }

    public final int getBoneCount(int drawSlot) {
        return this.slots.get(drawSlot).boneCount;
    }

    public final int registerDraw(
            BakedGeoModel model,
            @Nullable GeoAnimationData animationData,
            @Nullable String clipName,
            ResourceLocation texture,
            RenderType renderType,
            @Nullable ChaosShaderEffect effect,
            float boundingRadius,
            ResourceLocation modelId
    ) {
        int poseBuckets = ChaosModelRenderSettings.poseBuckets(modelId);
        ModelKey key = new ModelKey(model, clipName, texture, renderType, effect);
        Integer existing = this.slotsByModel.get(key);
        if (existing != null) {
            return existing;
        }

        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(model);
        ChaosEngineMeshArena.ArenaMesh arenaMesh =
                ensureArena(mesh).upload(mesh, fixedBones(mesh, animationData, clipName, effect));
        int poseBase = this.poseBank.bake(mesh, model, animationData, clipName, poseBuckets);
        int boneCount = mesh.getIndexedBones().size();
        int bucketCount = animationData != null && clipName != null && animationData.get(clipName) != null
                ? poseBuckets
                : 1;

        DrawSlot slot = new DrawSlot(
                texture,
                renderType,
                programFor(effect),
                arenaMesh,
                poseBase,
                bucketCount,
                boneCount,
                boundingRadius,
                ChaosModelRenderSettings.lodDistances(modelId));
        int slotIndex = this.slots.size();
        this.slots.add(slot);
        this.slotsByModel.put(key, slotIndex);
        this.layoutDirty = true;
        return slotIndex;
    }

    private static BitSet fixedBones(ChaosGpuGeoMesh mesh, @Nullable GeoAnimationData animationData,
            @Nullable String clipName, @Nullable ChaosShaderEffect effect) {
        BitSet fixed = new BitSet();
        if (effect != null && effect.vertexSource() != null) {
            return fixed;
        }
        GeoAnimationData.AnimationClip clip =
                animationData != null && clipName != null ? animationData.get(clipName) : null;
        List<GeoBone> bones = mesh.getIndexedBones();
        for (int index = 0; index < bones.size(); index++) {
            boolean isFixed = true;
            for (GeoBone bone = bones.get(index); bone != null && isFixed; bone = bone.getParent()) {
                isFixed = bone.getInitialRotX() == 0.0f && bone.getInitialRotY() == 0.0f
                        && bone.getInitialRotZ() == 0.0f
                        && (clip == null || !clip.bones().containsKey(bone.getName()));
            }
            fixed.set(index, isFixed);
        }
        return fixed;
    }

    protected final DrawSlotInfo drawSlotInfo(int drawSlot) {
        DrawSlot slot = this.slots.get(drawSlot);
        return new DrawSlotInfo(slot.poseBase, slot.bucketCount, slot.boneCount, slot.boundingRadius);
    }

    protected final void onInstanceAdded(int drawSlot) {
        this.slots.get(drawSlot).instanceCount++;
        this.liveInstanceCount++;
        this.layoutDirty = true;
    }

    private ChaosEngineMeshArena ensureArena(ChaosGpuGeoMesh mesh) {
        ChaosEngineMeshArena existing = this.arena;
        if (existing != null) {
            return existing;
        }

        ChaosEngineMeshArena created =
                new ChaosEngineMeshArena(this.initialArenaVertices, mesh.getVertexStride(), this.visibleBufferId);
        this.arena = created;
        return created;
    }

    public final void removeInstance(int drawSlot, int instanceSlot) {
        storage().free(instanceSlot);
        DrawSlot slot = this.slots.get(drawSlot);
        if (slot.instanceCount > 0) {
            slot.instanceCount--;
            this.liveInstanceCount--;
        }
        this.layoutDirty = true;
    }

    public final void updateInstanceLight(int instanceSlot, int packedLight) {
        storage().writePackedLight(instanceSlot, packedLight);
    }

    public final void clear() {
        storage().clear();
        this.slots.clear();
        this.slotsByModel.clear();
        this.drawRuns.clear();
        this.liveInstanceCount = 0;
        this.layoutDirty = true;
    }

    public final void resetGpuAllocations() {
        if (this.arena != null) {
            this.arena.close();
            this.arena = null;
        }
        this.poseBank.close();
        this.poseBank = new ChaosEnginePoseBank(this.poseBankInitialCapacity);
        onPoseBankReplaced(this.poseBank.getBufferId());
        clear();
    }

    public final void render(ChaosWorldRenderContext context) {
        if (this.liveInstanceCount == 0 || this.slots.isEmpty()) {
            return;
        }

        Camera camera = context.camera();
        if (camera == null || context.poseStack() == null) {
            return;
        }

        if (this.layoutDirty) {
            rebuildLayout();
        }

        storage().flush();

        int cameraBlockX = (int) Math.floor(camera.getPosition().x);
        int cameraBlockY = (int) Math.floor(camera.getPosition().y);
        int cameraBlockZ = (int) Math.floor(camera.getPosition().z);
        float cameraFracX = (float) (camera.getPosition().x - cameraBlockX);
        float cameraFracY = (float) (camera.getPosition().y - cameraBlockY);
        float cameraFracZ = (float) (camera.getPosition().z - cameraBlockZ);

        Matrix4f viewMatrix = this.viewMatrixScratch
                .set(ChaosGpu.executor().hostGlobals().modelViewMatrix())
                .mul(context.poseStack().last().pose());
        this.combinedMatrix.set(context.projectionMatrix()).mul(viewMatrix);

        boolean twoPass = this.cullUniforms.cullPhase != -1 && this.cullUniforms.hiZEnabled != -1
                && ChaosEngineConfig.isOcclusionCullingEnabled() && !ChaosShaderPackRendering.isShaderPackActive();
        if (twoPass) {
            ensureHistoryCapacity(storage().getScanCount());
        }
        uploadCommandTemplate();
        dispatchCull(twoPass ? PHASE_FIRST : PHASE_SINGLE, cameraBlockX, cameraBlockY, cameraBlockZ,
                cameraFracX, cameraFracY, cameraFracZ);
        drawVisible(context, viewMatrix, cameraBlockX, cameraBlockY, cameraBlockZ,
                cameraFracX, cameraFracY, cameraFracZ);
        if (twoPass) {
            uploadCommandTemplate();
            dispatchCull(PHASE_SECOND, cameraBlockX, cameraBlockY, cameraBlockZ,
                    cameraFracX, cameraFracY, cameraFracZ);
            drawVisible(context, viewMatrix, cameraBlockX, cameraBlockY, cameraBlockZ,
                    cameraFracX, cameraFracY, cameraFracZ);
        }
    }

    private void ensureHistoryCapacity(int requiredInstances) {
        if (requiredInstances <= this.historyCapacity) {
            return;
        }
        int newCapacity = Math.max(256, this.historyCapacity);
        while (newCapacity < requiredInstances) {
            newCapacity = newCapacity + (newCapacity >> 1) + 256;
        }
        if (this.historyBufferId != null) {
            this.historyBufferId.close();
        }
        this.historyBufferId = ChaosGpu.executor().createBuffer("ChaosEngineRetainedScene.history",
                (long) newCapacity * Integer.BYTES, ChaosGpuBufferUsage.DYNAMIC);
        ChaosGpu.executor().clearBuffer(this.historyBufferId);
        this.historyCapacity = newCapacity;
    }

    private void dispatchCull(
            int phase,
            int cameraBlockX,
            int cameraBlockY,
            int cameraBlockZ,
            float cameraFracX,
            float cameraFracY,
            float cameraFracZ
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!usesSectionVisibility()) {
            this.sectionVisibility.deactivate();
        } else if (this.sectionVisibility.begin(cameraBlockX + cameraFracX, cameraBlockZ + cameraFracZ,
                minecraft.level, maxRenderDistanceBlocks())) {
            markOccupiedSections(this.sectionVisibility);
        }
        try (ChaosGpuComputePass pass = ChaosGpu.executor().beginComputePass("ChaosEngineRetainedScene.dispatchCull")) {
            pass.setPipeline(this.cullProgram);
            this.sectionVisibility.apply(pass, ChaosGpuLayout.BINDING_ENGINE_HIDDEN_SECTIONS, this.cullUniforms.sectionCullEnabled,
                    this.cullUniforms.sectionGridOrigin, this.cullUniforms.sectionGridSize);
            pass.uniformInt(this.cullUniforms.instanceCount, storage().getScanCount());
            pass.uniformInt(this.cullUniforms.slotCount, this.slots.size());
            pass.uniformInt3(
                    this.cullUniforms.cameraBlock, cameraBlockX, cameraBlockY, cameraBlockZ);
            pass.uniformFloat3(
                    this.cullUniforms.cameraFrac, cameraFracX, cameraFracY, cameraFracZ);
            float maxDistance = maxRenderDistanceBlocks();
            pass.uniformFloat(this.cullUniforms.maxDistance, maxDistance);
            pass.uniformFloat3(this.cullUniforms.lodDistances,
                    maxDistance * ChaosEngineConfig.getLodDistanceFraction(1),
                    maxDistance * ChaosEngineConfig.getLodDistanceFraction(2),
                    maxDistance * ChaosEngineConfig.getLodDistanceFraction(3));
            pass.uniformInt(this.cullUniforms.cullPhase, phase);
            bindHiZ(pass, phase != PHASE_FIRST);
            if (phase != PHASE_SINGLE) {
                pass.bind(this.bindings.clear().storage(ChaosGpuLayout.BINDING_ENGINE_HISTORY, this.historyBufferId));
            }

            this.planeScratch.clear();
            writePlane(Matrix4fc.PLANE_NX);
            writePlane(Matrix4fc.PLANE_PX);
            writePlane(Matrix4fc.PLANE_NY);
            writePlane(Matrix4fc.PLANE_PY);
            writePlane(Matrix4fc.PLANE_NZ);
            writePlane(Matrix4fc.PLANE_PZ);
            this.planeScratch.flip();
            pass.uniformFloat4Array(this.cullUniforms.frustumPlanes, this.planeScratch);

            pass.bind(this.bindings.clear()
                    .storage(ChaosGpuLayout.BINDING_ENGINE_INSTANCES, storage().getBufferId())
                    .storage(ChaosGpuLayout.BINDING_ENGINE_COMMANDS, this.commandBufferId)
                    .storage(ChaosGpuLayout.BINDING_ENGINE_VISIBLE, this.visibleBufferId));

            int groups = (storage().getScanCount() + ChaosGpuLayout.WORKGROUP_ENGINE_CULL - 1) / ChaosGpuLayout.WORKGROUP_ENGINE_CULL;
            pass.dispatch(Math.max(groups, 1), 1, 1);
            pass.barrier(CULL_BARRIERS);
        }
        ChaosGpu.executor().checkErrors("ChaosEngineRetainedScene.dispatchCull");
    }

    private void bindHiZ(ChaosGpuComputePass pass, boolean build) {
        boolean enabled = false;
        if (build && this.cullUniforms.hiZEnabled != -1 && ChaosEngineConfig.isOcclusionCullingEnabled()
                && !ChaosShaderPackRendering.isShaderPackActive()) {
            if (this.hiZ == null) {
                this.hiZ = new ChaosEngineHiZ();
            }
            enabled = this.hiZ.build(pass);
            pass.setPipeline(this.cullProgram);
        }
        pass.uniformInt(this.cullUniforms.hiZEnabled, enabled ? 1 : 0);
        if (enabled) {
            pass.uniformInt(this.cullUniforms.hiZLevels, this.hiZ.levels());
            pass.uniformFloat2(this.cullUniforms.hiZScale, this.hiZ.scaleX(), this.hiZ.scaleY());
            pass.uniformMatrix4(this.cullUniforms.hiZViewProj, this.combinedMatrix);
            pass.uniformInt(this.cullUniforms.hiZSampler, ChaosGpuLayout.UNIT_ENGINE_HIZ);
        }
    }


    protected float maxRenderDistanceBlocks() {
        return ChaosEngineConfig.getMaxRenderDistanceBlocks();
    }

    private void writePlane(int plane) {
        this.combinedMatrix.frustumPlane(plane, this.planeScratchVector);
        this.planeScratch.put(this.planeScratchVector.x);
        this.planeScratch.put(this.planeScratchVector.y);
        this.planeScratch.put(this.planeScratchVector.z);
        this.planeScratch.put(this.planeScratchVector.w);
    }

    private void drawVisible(
            ChaosWorldRenderContext context,
            Matrix4f modelView,
            int cameraBlockX,
            int cameraBlockY,
            int cameraBlockZ,
            float cameraFracX,
            float cameraFracY,
            float cameraFracZ
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gameRenderer.lightTexture().turnOnLightLayer();

        ChaosEngineMeshArena boundArena = requireArena();
        try (ChaosGpuRenderPass pass = ChaosGpu.executor().beginRenderPass("ChaosEngineRetainedScene.drawVisible")) {
            pass.setIndirectBuffer(this.commandBufferId);

            boolean drewWithShaderPack = tryDrawShaderPack(
                    pass, context, modelView, boundArena,
                    cameraBlockX, cameraBlockY, cameraBlockZ, cameraFracX, cameraFracY, cameraFracZ);
            if (!drewWithShaderPack) {
                drawVisibleCore(
                        pass, context, modelView, boundArena,
                        ChaosGpu.executor().lightmapTexture(),
                        cameraBlockX, cameraBlockY, cameraBlockZ, cameraFracX, cameraFracY, cameraFracZ);
            }

            pass.setIndirectBuffer(null);
            boundArena.unbind(pass);
            pass.setPipeline(null);
        }
        minecraft.gameRenderer.lightTexture().turnOffLightLayer();
        ChaosGpu.executor().checkErrors("ChaosEngineRetainedScene.drawVisible");
    }

    private void drawVisibleCore(
            ChaosGpuRenderPass pass,
            ChaosWorldRenderContext context,
            Matrix4f modelView,
            ChaosEngineMeshArena boundArena,
            ChaosGpuTexture lightmapTexture,
            int cameraBlockX,
            int cameraBlockY,
            int cameraBlockZ,
            float cameraFracX,
            float cameraFracY,
            float cameraFracZ
    ) {
        pass.bind(this.bindings.clear()
                .storage(ChaosGpuLayout.BINDING_ENGINE_INSTANCES, storage().getBufferId())
                .storage(ChaosGpuLayout.BINDING_ENGINE_POSES, this.poseBank.getBufferId())
                .texture2D(2, lightmapTexture));
        boundArena.bind(pass);

        int frame = ++this.drawFrame;
        DrawProgram boundProgram = null;
        for (DrawRun run : this.drawRuns) {
            RenderType renderType = run.renderType();
            renderType.setupRenderState();
            pass.setRenderState(CULL_STATE);
            DrawProgram program = run.program();
            if (program != boundProgram) {
                boundProgram = program;
                pass.setPipeline(program.pipeline);
                if (program.primedFrame != frame) {
                    program.primedFrame = frame;
                    applyDrawUniforms(pass, program, context, modelView, cameraBlockX, cameraBlockY, cameraBlockZ,
                            cameraFracX, cameraFracY, cameraFracZ);
                }
            }
            this.bindings.clear();
            if (program.mask != null) {
                this.bindings.texture2D(ChaosGpuLayout.UNIT_ENGINE_EFFECT_MASK, ChaosGpu.executor().minecraftTexture(program.mask));
            }
            pass.bind(this.bindings.texture2D(0, ChaosGpu.executor().minecraftTexture(run.texture())));
            drawRun(pass, run);
            renderType.clearRenderState();
        }
    }

    private void drawRun(ChaosGpuRenderPass pass, DrawRun run) {
        pass.multiDrawIndexedIndirect(commandOffset(run.firstSlot(), 0), run.slotCount() * ChaosGpuLayout.MESH_LANES,
                ChaosGpuLayout.INDIRECT_COMMAND_BYTES);
    }

    protected final void drawDepthPrepass(
            ChaosGpuRenderPass pass,
            ChaosWorldRenderContext context,
            Matrix4f modelView,
            ChaosEngineMeshArena boundArena,
            int firstRun,
            int endRun,
            int cameraBlockX,
            int cameraBlockY,
            int cameraBlockZ,
            float cameraFracX,
            float cameraFracY,
            float cameraFracZ
    ) {
        pass.bind(this.bindings.clear()
                .storage(ChaosGpuLayout.BINDING_ENGINE_INSTANCES, storage().getBufferId())
                .storage(ChaosGpuLayout.BINDING_ENGINE_POSES, this.poseBank.getBufferId()));
        boundArena.bind(pass);

        pass.setRenderState(DEPTH_PREPASS_STATE);
        float alphaCutoff = ChaosRetainedRenderSettings.get().alphaCutoff();
        DrawProgram boundProgram = null;
        for (int runIndex = firstRun; runIndex < endRun; runIndex++) {
            DrawRun run = this.drawRuns.get(runIndex);
            if (!writesDepth(run)) {
                continue;
            }
            DrawProgram program = run.program();
            if (program != boundProgram) {
                boundProgram = program;
                pass.setPipeline(program.pipeline);
                DrawUniforms uniforms = program.uniforms;
                pass.uniformMatrix4(uniforms.projectionMatrix, context.projectionMatrix());
                pass.uniformMatrix4(uniforms.modelViewMatrix, modelView);
                pass.uniformInt3(uniforms.cameraBlock, cameraBlockX, cameraBlockY, cameraBlockZ);
                pass.uniformFloat3(uniforms.cameraFrac, cameraFracX, cameraFracY, cameraFracZ);
                pass.uniformFloat(uniforms.engineTime, ChaosEngineConfig.currentAnimationSeconds());
                pass.uniformFloat(uniforms.partialTick, context.partialTick());
                pass.uniformInt(uniforms.sampler0, 0);
                pass.uniformInt(uniforms.sampler2, 0);
                pass.uniformInt(uniforms.effectMask, 0);
                pass.uniformInt(uniforms.hasEffectMask, 0);
                pass.uniformInt3(uniforms.colorVolumeSize, 0, 0, 0);
                pass.uniformFloat(uniforms.alphaCutoff, alphaCutoff);
                program.primedFrame = 0;
            }
            pass.bind(this.bindings.clear().texture2D(0, ChaosGpu.executor().minecraftTexture(run.texture())));
            drawRun(pass, run);
        }
        pass.setRenderState(DEPTH_PREPASS_RESTORE_STATE);
    }

    protected static boolean writesDepth(DrawRun run) {
        return run.renderType() != RenderType.entityTranslucent(run.texture());
    }

    private static void applyDrawUniforms(
            ChaosGpuPass pass,
            DrawProgram program,
            ChaosWorldRenderContext context,
            Matrix4f modelView,
            int cameraBlockX,
            int cameraBlockY,
            int cameraBlockZ,
            float cameraFracX,
            float cameraFracY,
            float cameraFracZ
    ) {
        DrawUniforms uniforms = program.uniforms;
        pass.uniformMatrix4(uniforms.projectionMatrix, context.projectionMatrix());
        pass.uniformMatrix4(uniforms.modelViewMatrix, modelView);
        pass.uniformInt3(uniforms.cameraBlock, cameraBlockX, cameraBlockY, cameraBlockZ);
        pass.uniformFloat3(
                uniforms.cameraFrac, cameraFracX, cameraFracY, cameraFracZ);
        pass.uniformFloat(uniforms.engineTime, ChaosEngineConfig.currentAnimationSeconds());
        pass.uniformFloat(uniforms.partialTick, context.partialTick());
        pass.uniformInt(uniforms.sampler0, 0);
        pass.uniformInt(uniforms.sampler2, 2);
        pass.uniformInt(uniforms.effectMask, ChaosGpuLayout.UNIT_ENGINE_EFFECT_MASK);
        pass.uniformInt(uniforms.hasEffectMask, program.mask != null ? 1 : 0);
        ChaosRetainedRenderSettings settings = ChaosRetainedRenderSettings.get();
        pass.uniformFloat(uniforms.alphaCutoff, settings.alphaCutoff());
        pass.uniformFloat2(uniforms.shading, settings.ambient(), settings.diffuse());
        pass.uniformFloat3(
                uniforms.light0Direction, settings.light0X(), settings.light0Y(), settings.light0Z());
        pass.uniformFloat3(
                uniforms.light1Direction, settings.light1X(), settings.light1Y(), settings.light1Z());
        if (ChaosGpuWorldLightVolumeStorage.ensureColorVolumeReady()) {
            pass.uniformInt3(uniforms.colorVolumeOffset,
                    cameraBlockX - ChaosGpuWorldLightVolumeStorage.getBlockOriginX(),
                    cameraBlockY - ChaosGpuWorldLightVolumeStorage.getBlockOriginY(),
                    cameraBlockZ - ChaosGpuWorldLightVolumeStorage.getBlockOriginZ());
            pass.uniformInt3(uniforms.colorVolumeSize,
                    ChaosGpuWorldLightVolumeStorage.getVolumeSizeX(),
                    ChaosGpuWorldLightVolumeStorage.getVolumeSizeY(),
                    ChaosGpuWorldLightVolumeStorage.getVolumeSizeZ());
            pass.uniformInt(uniforms.colorVolumeSampler, ChaosGpuLayout.UNIT_COLOR_LIGHT_VOLUME);
            ChaosGpuWorldLightVolumeStorage.bindColorTexture(pass, ChaosGpuLayout.UNIT_COLOR_LIGHT_VOLUME);
        } else {
            pass.uniformInt3(uniforms.colorVolumeSize, 0, 0, 0);
        }

        ChaosGpuHostGlobals host = ChaosGpu.executor().hostGlobals();
        float[] fogColor = host.fogColor();
        pass.uniformFloat4(
                uniforms.fogColor, fogColor[0], fogColor[1], fogColor[2], fogColor[3]);
        pass.uniformFloat(uniforms.fogStart, host.fogStart());
        pass.uniformFloat(uniforms.fogEnd, host.fogEnd());
    }

    private void rebuildLayout() {
        int commandBytes = this.slots.size() * ChaosGpuLayout.MESH_LANES * ChaosGpuLayout.INDIRECT_COMMAND_BYTES;
        int requiredCommandBytes = Math.max(1, this.slots.size()) * (ChaosGpuLayout.MESH_LANES * ChaosGpuLayout.INDIRECT_COMMAND_BYTES + ChaosGpuLayout.LOD_ENTRY_BYTES);
        if (this.commandMirror.capacity() < requiredCommandBytes) {
            MemoryUtil.memFree(this.commandMirror);
            this.commandMirror = MemoryUtil.memAlloc(requiredCommandBytes).order(ByteOrder.nativeOrder());
            this.commandBufferId.close();
            this.commandBufferId = ChaosGpu.executor().createBuffer("ChaosEngineRetainedScene.commands",
                    requiredCommandBytes, ChaosGpuBufferUsage.DYNAMIC);
        }

        int baseInstance = 0;
        for (int index = 0; index < this.slots.size(); index++) {
            DrawSlot slot = this.slots.get(index);
            slot.baseInstance = baseInstance;
            baseInstance += slot.instanceCount * ChaosGpuLayout.MESH_LANES;

            for (int lane = 0; lane < ChaosGpuLayout.MESH_LANES; lane++) {
                int offset = (int) commandOffset(index, lane);
                this.commandMirror.putInt(offset, slot.mesh.indexCount(lane));
                this.commandMirror.putInt(offset + 4, 0);
                this.commandMirror.putInt(offset + 8, slot.mesh.firstIndex(lane));
                this.commandMirror.putInt(offset + 12, slot.mesh.baseVertex());
                this.commandMirror.putInt(offset + 16, slot.baseInstance + lane * slot.instanceCount);
            }
            int lodOffset = commandBytes + index * ChaosGpuLayout.LOD_ENTRY_BYTES;
            for (int level = 0; level < 3; level++) {
                this.commandMirror.putFloat(lodOffset + level * Float.BYTES,
                        slot.lodFractions == null ? -1.0f : slot.lodFractions[level]);
            }
        }
        ByteBuffer lodTable = this.commandMirror.duplicate().order(ByteOrder.nativeOrder());
        lodTable.position(commandBytes).limit(commandBytes + this.slots.size() * ChaosGpuLayout.LOD_ENTRY_BYTES);
        ChaosGpu.executor().writeBuffer(this.commandBufferId, commandBytes, lodTable);

        ensureVisibleCapacity(baseInstance);
        rebuildDrawRuns();
        this.layoutDirty = false;
    }

    private void ensureVisibleCapacity(int requiredInstances) {
        if (requiredInstances <= this.visibleCapacity) {
            return;
        }

        int newCapacity = this.visibleCapacity;
        while (newCapacity < requiredInstances) {
            newCapacity = newCapacity + (newCapacity >> 1) + 256;
        }

        this.visibleBufferId.close();
        this.visibleBufferId = ChaosGpu.executor().createBuffer("ChaosEngineRetainedScene.visible",
                (long) newCapacity * Integer.BYTES, ChaosGpuBufferUsage.DYNAMIC);
        this.visibleCapacity = newCapacity;
        if (this.arena != null) {
            this.arena.rebindVisibleIdBuffer(this.visibleBufferId);
        }
        onVisibleBufferResized(this.visibleBufferId);
    }

    private void rebuildDrawRuns() {
        this.drawRuns.clear();
        int index = 0;
        while (index < this.slots.size()) {
            DrawSlot first = this.slots.get(index);
            int runLength = 1;
            while (index + runLength < this.slots.size()) {
                DrawSlot candidate = this.slots.get(index + runLength);
                if (!candidate.texture.equals(first.texture) || candidate.renderType != first.renderType
                        || candidate.program != first.program) {
                    break;
                }
                runLength++;
            }

            this.drawRuns.add(new DrawRun(first.texture, first.renderType, first.program, index, runLength));
            index += runLength;
        }
    }

    private void uploadCommandTemplate() {
        int commandCount = this.slots.size() * ChaosGpuLayout.MESH_LANES;
        for (int index = 0; index < commandCount; index++) {
            this.commandMirror.putInt(index * ChaosGpuLayout.INDIRECT_COMMAND_BYTES + 4, 0);
        }

        ByteBuffer slice = this.commandMirror.duplicate().order(ByteOrder.nativeOrder());
        slice.position(0).limit(commandCount * ChaosGpuLayout.INDIRECT_COMMAND_BYTES);
        ChaosGpu.executor().writeBuffer(this.commandBufferId, 0L, slice);
    }

    @Override
    public void close() {
        storage().close();
        this.poseBank.close();
        if (this.arena != null) {
            this.arena.close();
        }
        this.commandBufferId.close();
        this.visibleBufferId.close();
        if (this.historyBufferId != null) {
            this.historyBufferId.close();
        }
        this.cullProgram.close();
        if (this.hiZ != null) {
            this.hiZ.close();
            this.hiZ = null;
        }
        this.sectionVisibility.close();
        for (DrawProgram program : this.effectPrograms.values()) {
            if (program != this.baseProgram) {
                program.pipeline.close();
            }
        }
        this.effectPrograms.clear();
        this.baseProgram.pipeline.close();
        if (this.commandMirror != null) {
            MemoryUtil.memFree(this.commandMirror);
            this.commandMirror = null;
        }
        MemoryUtil.memFree(this.planeScratch);
        this.slots.clear();
        this.slotsByModel.clear();
        this.drawRuns.clear();
    }

    protected record DrawSlotInfo(int poseBase, int bucketCount, int boneCount, float boundingRadius) {
    }

    private record ModelKey(
            BakedGeoModel model,
            @Nullable String clipName,
            ResourceLocation texture,
            RenderType renderType,
            @Nullable ChaosShaderEffect effect
    ) {
    }

    protected record DrawRun(
            ResourceLocation texture, RenderType renderType, DrawProgram program, int firstSlot, int slotCount) {
    }

    protected static final class DrawProgram {
        private final ChaosGpuPipeline pipeline;
        private final DrawUniforms uniforms;

        private final @Nullable ResourceLocation mask;
        private int primedFrame;

        private DrawProgram(ChaosGpuPipeline pipeline, @Nullable ResourceLocation mask) {
            this.pipeline = pipeline;
            this.mask = mask;
            this.uniforms = new DrawUniforms(pipeline);
        }
    }

    private static final class DrawSlot {
        private final ResourceLocation texture;
        private final RenderType renderType;
        private final DrawProgram program;
        private final ChaosEngineMeshArena.ArenaMesh mesh;
        private final int poseBase;
        private final int bucketCount;
        private final int boneCount;
        private final float boundingRadius;
        private final float @Nullable [] lodFractions;
        private int instanceCount;
        private int baseInstance;

        private DrawSlot(
                ResourceLocation texture,
                RenderType renderType,
                DrawProgram program,
                ChaosEngineMeshArena.ArenaMesh mesh,
                int poseBase,
                int bucketCount,
                int boneCount,
                float boundingRadius,
                float @Nullable [] lodFractions
        ) {
            this.texture = texture;
            this.renderType = renderType;
            this.program = program;
            this.mesh = mesh;
            this.poseBase = poseBase;
            this.bucketCount = bucketCount;
            this.boneCount = boneCount;
            this.boundingRadius = boundingRadius;
            this.lodFractions = lodFractions;
        }
    }

    private static final class CullUniforms {
        private final int instanceCount;
        private final int slotCount;
        private final int cameraBlock;
        private final int cameraFrac;
        private final int maxDistance;
        private final int lodDistances;
        private final int frustumPlanes;
        private final int sectionCullEnabled;
        private final int sectionGridOrigin;
        private final int sectionGridSize;
        private final int hiZEnabled;
        private final int hiZLevels;
        private final int hiZScale;
        private final int hiZViewProj;
        private final int hiZSampler;
        private final int cullPhase;

        private CullUniforms(ChaosGpuPipeline program) {
            this.sectionCullEnabled = program.uniform("SectionCullEnabled");
            this.sectionGridOrigin = program.uniform("SectionGridOrigin");
            this.sectionGridSize = program.uniform("SectionGridSize");
            this.instanceCount = program.uniform("InstanceCount");
            this.slotCount = program.uniform("SlotCount");
            this.cameraBlock = program.uniform("CameraBlock");
            this.cameraFrac = program.uniform("CameraFrac");
            this.maxDistance = program.uniform("MaxDistance");
            this.lodDistances = program.uniform("LodDistances");
            this.frustumPlanes = program.uniform("FrustumPlanes");
            this.hiZEnabled = program.uniform("HiZEnabled");
            this.hiZLevels = program.uniform("HiZLevels");
            this.hiZScale = program.uniform("HiZScale");
            this.hiZViewProj = program.uniform("HiZViewProj");
            this.hiZSampler = program.uniform("HiZSampler");
            this.cullPhase = program.uniform("CullPhase");
        }
    }

    private static final class DrawUniforms {
        private final int projectionMatrix;
        private final int modelViewMatrix;
        private final int cameraBlock;
        private final int cameraFrac;
        private final int engineTime;
        private final int partialTick;
        private final int sampler0;
        private final int sampler2;
        private final int effectMask;
        private final int hasEffectMask;
        private final int fogColor;
        private final int fogStart;
        private final int fogEnd;
        private final int alphaCutoff;
        private final int shading;
        private final int light0Direction;
        private final int light1Direction;
        private final int colorVolumeOffset;
        private final int colorVolumeSize;
        private final int colorVolumeSampler;

        private DrawUniforms(ChaosGpuPipeline program) {
            this.projectionMatrix = program.uniform("ProjMat");
            this.modelViewMatrix = program.uniform("ModelViewMat");
            this.cameraBlock = program.uniform("CameraBlock");
            this.cameraFrac = program.uniform("CameraFrac");
            this.engineTime = program.uniform("EngineTime");
            this.partialTick = program.uniform("PartialTick");
            this.sampler0 = program.uniform("Sampler0");
            this.sampler2 = program.uniform("Sampler2");
            this.effectMask = program.uniform("ChaosEffectMask");
            this.hasEffectMask = program.uniform("ChaosEffectHasMask");
            this.fogColor = program.uniform("FogColor");
            this.fogStart = program.uniform("FogStart");
            this.fogEnd = program.uniform("FogEnd");
            this.alphaCutoff = program.uniform("AlphaCutoff");
            this.shading = program.uniform("Shading");
            this.light0Direction = program.uniform("Light0Direction");
            this.light1Direction = program.uniform("Light1Direction");
            this.colorVolumeOffset = program.uniform("ColoredLightVolumeOffset");
            this.colorVolumeSize = program.uniform("ColoredLightVolumeSize");
            this.colorVolumeSampler = program.uniform("ColoredLightVolumeSampler");
        }
    }

}
