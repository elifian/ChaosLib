package dev.elifian.chaoslib.engine;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.gpu.debug.ChaosGlDebug;
import dev.elifian.chaoslib.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.gpu.shader.ChaosGpuShaderSources;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderContext;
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
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Everything the retained ChaosEngine scenes share, regardless of whether the instances behind them are
 * blocks or entities: draw-slot registration and pose baking, the command/visible buffers, GPU frustum
 * culling, and the indirect draw loop. Per frame, CPU work is one buffer flush plus a few GL calls; draw
 * call count is proportional to draw slots (materials times models), never to the number of rendered
 * objects.
 *
 * <p>What is genuinely different between a block and an entity - the instance record layout, whether a
 * shader-pack (Iris) fast path exists, how a resized visible buffer is republished to Iris's texture-buffer
 * views - stays in {@code ChaosEngineBlockScene} / {@code ChaosEngineEntityScene} behind the hooks below.
 */
@ClientOnly
public abstract class ChaosEngineRetainedScene implements AutoCloseable {
    private static final int BINDING_INSTANCES = 0;
    private static final int BINDING_COMMANDS = 1;
    private static final int BINDING_VISIBLE = 2;
    private static final int BINDING_POSES = 4;

    private static final int COMMAND_BYTES = 4 * Integer.BYTES;
    private static final int CULL_GROUP_SIZE = 64;
    private static final int DEFAULT_POSE_BUCKETS = 64;

    private static final float LIGHT0_X = 0.2f;
    private static final float LIGHT0_Y = 1.0f;
    private static final float LIGHT0_Z = -0.7f;
    private static final float LIGHT1_X = -0.2f;
    private static final float LIGHT1_Y = 1.0f;
    private static final float LIGHT1_Z = 0.7f;

    private final int initialArenaVertices;
    private final int poseBankInitialCapacity;
    private ChaosEnginePoseBank poseBank;
    private @Nullable ChaosEngineMeshArena arena;

    private final List<DrawSlot> slots = new ArrayList<>();
    private final Map<ModelKey, Integer> slotsByModel = new HashMap<>();
    private final List<DrawRun> drawRuns = new ArrayList<>();

    private final int cullProgram;
    private final CullUniforms cullUniforms;
    private final String drawVertexSource;
    private final String drawFragmentSource;
    private final DrawProgram baseProgram;
    /** Programs with a shader effect spliced in, compiled on first registration; failures map to the base. */
    private final Map<ChaosShaderEffect, DrawProgram> effectPrograms = new IdentityHashMap<>();

    private int commandBufferId;
    private ByteBuffer commandMirror;
    private int visibleBufferId;
    private int visibleCapacity;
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
        this.visibleBufferId = ChaosEngineGl.createStorageBuffer(
                (long) this.visibleCapacity * Integer.BYTES, ChaosEngineGl.BufferUsage.DYNAMIC);

        this.commandMirror = MemoryUtil.memAlloc(16 * COMMAND_BYTES).order(ByteOrder.nativeOrder());
        this.commandBufferId = ChaosEngineGl.createStorageBuffer(
                (long) 16 * COMMAND_BYTES, ChaosEngineGl.BufferUsage.DYNAMIC);

        this.cullProgram = ChaosEngineGl.createComputeProgram(cullShader);
        this.cullUniforms = new CullUniforms(this.cullProgram);
        this.drawVertexSource = ChaosGpuShaderSources.load(drawVertexShader);
        this.drawFragmentSource = ChaosGpuShaderSources.load(drawFragmentShader);
        this.baseProgram = new DrawProgram(ChaosEngineGl.createDrawProgramFromSources(
                spliceEffect(this.drawVertexSource, VERTEX_HOOK_STUB),
                spliceEffect(this.drawFragmentSource, FRAGMENT_HOOK_STUB),
                drawVertexShader + " + " + drawFragmentShader), null);
    }

    /** Texture unit of an effect's mask; 0 is the model texture, 2 the lightmap. */
    private static final int MASK_UNIT = 3;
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

    /**
     * The draw program for {@code effect}, compiling it on first use. A mod effect whose GLSL does not
     * compile is logged once and drawn with the base program, so a broken effect never breaks rendering.
     */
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
            created = new DrawProgram(ChaosEngineGl.createDrawProgramFromSources(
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

    /** Returns the concrete instance table backing this scene. */
    protected abstract ChaosEngineInstanceStorage storage();

    /**
     * Draws the visible instances through an active shader pack's own program instead of
     * {@link #drawVisibleCore}. Returns {@code false} (the default) when no such fast path applies, in
     * which case the caller falls back to the core program.
     */
    protected boolean tryDrawShaderPack(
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

    /** Called after the visible-id buffer is reallocated, so a subclass can republish its own views of it. */
    protected void onVisibleBufferResized(int newVisibleBufferId) {
    }

    protected final ChaosEnginePoseBank poseBank() {
        return this.poseBank;
    }

    protected final int visibleBufferId() {
        return this.visibleBufferId;
    }

    protected final ChaosEngineMeshArena requireArena() {
        return Objects.requireNonNull(this.arena, "engine mesh arena");
    }

    protected final List<DrawRun> drawRuns() {
        return this.drawRuns;
    }

    /** Returns the base instance of a draw slot, valid only after the current frame's layout rebuild. */
    protected final int baseInstanceOf(int drawSlot) {
        return this.slots.get(drawSlot).baseInstance;
    }

    /** Returns the number of live instances currently registered. */
    public final int getLiveInstanceCount() {
        return this.liveInstanceCount;
    }

    /** Returns the number of draw slots, i.e. the per-frame CPU cost driver. */
    public final int getDrawSlotCount() {
        return this.slots.size();
    }

    /** Returns the bone count of a registered draw slot. */
    public final int getBoneCount(int drawSlot) {
        return this.slots.get(drawSlot).boneCount;
    }

    /**
     * Registers a model/clip/material/effect combination and returns its draw slot, baking the clip into
     * pose buckets on first use. Repeated registrations of the same combination reuse the existing slot.
     */
    public final int registerDraw(
            BakedGeoModel model,
            @Nullable GeoAnimationData animationData,
            @Nullable String clipName,
            ResourceLocation texture,
            RenderType renderType,
            @Nullable ChaosShaderEffect effect,
            float boundingRadius
    ) {
        ModelKey key = new ModelKey(model, clipName, texture, renderType, effect);
        Integer existing = this.slotsByModel.get(key);
        if (existing != null) {
            return existing;
        }

        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(model);
        int firstVertex = ensureArena(mesh).upload(mesh);
        int poseBase = this.poseBank.bake(mesh, model, animationData, clipName, DEFAULT_POSE_BUCKETS);
        int boneCount = mesh.getIndexedBones().size();
        int bucketCount = animationData != null && clipName != null && animationData.get(clipName) != null
                ? DEFAULT_POSE_BUCKETS
                : 1;

        DrawSlot slot = new DrawSlot(
                texture,
                renderType,
                programFor(effect),
                firstVertex,
                mesh.getInstancedVertexCount(),
                poseBase,
                bucketCount,
                boneCount,
                boundingRadius);
        int slotIndex = this.slots.size();
        this.slots.add(slot);
        this.slotsByModel.put(key, slotIndex);
        this.layoutDirty = true;
        return slotIndex;
    }

    /** Returns the baked pose/bone fields of a draw slot, for a concrete table's {@code write} call. */
    protected final DrawSlotInfo drawSlotInfo(int drawSlot) {
        DrawSlot slot = this.slots.get(drawSlot);
        return new DrawSlotInfo(slot.poseBase, slot.bucketCount, slot.boneCount, slot.boundingRadius);
    }

    /** Marks one more live instance against a draw slot; called by a subclass after writing its record. */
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

    /** Removes a previously added instance. */
    public final void removeInstance(int drawSlot, int instanceSlot) {
        storage().free(instanceSlot);
        DrawSlot slot = this.slots.get(drawSlot);
        if (slot.instanceCount > 0) {
            slot.instanceCount--;
            this.liveInstanceCount--;
        }
        this.layoutDirty = true;
    }

    /** Updates the cached lightmap of a live instance. */
    public final void updateInstanceLight(int instanceSlot, int packedLight) {
        storage().writePackedLight(instanceSlot, packedLight);
    }

    /** Drops every instance and draw slot, keeping GPU allocations for reuse. */
    public final void clear() {
        storage().clear();
        this.slots.clear();
        this.slotsByModel.clear();
        this.drawRuns.clear();
        this.liveInstanceCount = 0;
        this.layoutDirty = true;
    }

    /**
     * Fully releases GPU-side mesh and pose storage and recreates it empty, then calls {@link #clear()}.
     * {@link #clear()} alone keeps the arena/pose bank around under the assumption that draw slots dropped
     * today will mostly be re-registered against the *same* {@code ChaosGpuGeoMesh}/model objects (a plain
     * world switch where nothing reloaded) - both dedupe by mesh identity, so reuse is free. On a resource
     * reload every {@code BakedGeoModel} is rebuilt from scratch, so every mesh identity changes; without
     * this reset every reload would leave the old, now-unreachable-by-identity vertices/poses permanently
     * allocated and grow the GPU buffers without bound. Callers must not hold onto draw-slot or instance-slot
     * indices obtained before this call.
     */
    public final void resetGpuAllocations() {
        if (this.arena != null) {
            this.arena.close();
            this.arena = null;
        }
        this.poseBank.close();
        this.poseBank = new ChaosEnginePoseBank(this.poseBankInitialCapacity);
        clear();
    }

    /** Runs GPU culling and the indirect draws for the current frame. */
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
        uploadCommandTemplate();

        int cameraBlockX = (int) Math.floor(camera.getPosition().x);
        int cameraBlockY = (int) Math.floor(camera.getPosition().y);
        int cameraBlockZ = (int) Math.floor(camera.getPosition().z);
        float cameraFracX = (float) (camera.getPosition().x - cameraBlockX);
        float cameraFracY = (float) (camera.getPosition().y - cameraBlockY);
        float cameraFracZ = (float) (camera.getPosition().z - cameraBlockZ);

        // The camera rotation lives in different places per version: 1.20.1 hands it to LevelRenderer inside the
        // PoseStack (view bob included) and leaves the model-view stack identity, 1.21.1 does the opposite and
        // passes an identity PoseStack. Composing both is correct on either, without a preprocessor branch.
        Matrix4f viewMatrix = this.viewMatrixScratch
                .set(RenderSystem.getModelViewMatrix())
                .mul(context.poseStack().last().pose());
        this.combinedMatrix.set(context.projectionMatrix()).mul(viewMatrix);

        dispatchCull(cameraBlockX, cameraBlockY, cameraBlockZ, cameraFracX, cameraFracY, cameraFracZ);
        drawVisible(context, viewMatrix, cameraBlockX, cameraBlockY, cameraBlockZ,
                cameraFracX, cameraFracY, cameraFracZ);
    }

    private void dispatchCull(
            int cameraBlockX,
            int cameraBlockY,
            int cameraBlockZ,
            float cameraFracX,
            float cameraFracY,
            float cameraFracZ
    ) {
        ChaosEngineGl.useProgram(this.cullProgram);
        ChaosEngineGl.uniformInt(this.cullUniforms.instanceCount, storage().getScanCount());
        ChaosEngineGl.uniformInt3(
                this.cullUniforms.cameraBlock, cameraBlockX, cameraBlockY, cameraBlockZ);
        ChaosEngineGl.uniformFloat3(
                this.cullUniforms.cameraFrac, cameraFracX, cameraFracY, cameraFracZ);
        ChaosEngineGl.uniformFloat(
                this.cullUniforms.maxDistance, ChaosEngineConfig.getMaxRenderDistanceBlocks());

        this.planeScratch.clear();
        writePlane(Matrix4fc.PLANE_NX);
        writePlane(Matrix4fc.PLANE_PX);
        writePlane(Matrix4fc.PLANE_NY);
        writePlane(Matrix4fc.PLANE_PY);
        writePlane(Matrix4fc.PLANE_NZ);
        writePlane(Matrix4fc.PLANE_PZ);
        this.planeScratch.flip();
        ChaosEngineGl.uniformFloat4Array(this.cullUniforms.frustumPlanes, this.planeScratch);

        ChaosEngineGl.bindStorageBuffer(BINDING_INSTANCES, storage().getBufferId());
        ChaosEngineGl.bindStorageBuffer(BINDING_COMMANDS, this.commandBufferId);
        ChaosEngineGl.bindStorageBuffer(BINDING_VISIBLE, this.visibleBufferId);

        int groups = (storage().getScanCount() + CULL_GROUP_SIZE - 1) / CULL_GROUP_SIZE;
        ChaosEngineGl.dispatchVisibility(groups);
        ChaosGlDebug.check("ChaosEngineRetainedScene.dispatchCull");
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

        ChaosEngineGl.bindIndirectCommands(this.commandBufferId);
        ChaosEngineMeshArena boundArena = requireArena();

        boolean drewWithShaderPack = tryDrawShaderPack(
                context, modelView, boundArena,
                cameraBlockX, cameraBlockY, cameraBlockZ, cameraFracX, cameraFracY, cameraFracZ);
        if (!drewWithShaderPack) {
            drawVisibleCore(
                    context, modelView, boundArena, RenderSystem.getShaderTexture(2),
                    cameraBlockX, cameraBlockY, cameraBlockZ, cameraFracX, cameraFracY, cameraFracZ);
        }

        ChaosEngineGl.unbindIndirectCommands();
        boundArena.unbind();
        ChaosEngineGl.useProgram(0);
        minecraft.gameRenderer.lightTexture().turnOffLightLayer();
        ChaosGlDebug.check("ChaosEngineRetainedScene.drawVisible");
    }

    private void drawVisibleCore(
            ChaosWorldRenderContext context,
            Matrix4f modelView,
            ChaosEngineMeshArena boundArena,
            int lightmapTextureId,
            int cameraBlockX,
            int cameraBlockY,
            int cameraBlockZ,
            float cameraFracX,
            float cameraFracY,
            float cameraFracZ
    ) {
        ChaosEngineGl.bindStorageBuffer(BINDING_INSTANCES, storage().getBufferId());
        ChaosEngineGl.bindStorageBuffer(BINDING_POSES, this.poseBank.getBufferId());

        ChaosEngineGl.activateTextureUnit(2);
        ChaosEngineGl.bindTexture2D(lightmapTextureId);
        ChaosEngineGl.activateTextureUnit(0);
        boundArena.bind();

        int frame = ++this.drawFrame;
        for (DrawRun run : this.drawRuns) {
            RenderType renderType = run.renderType();
            renderType.setupRenderState();
            DrawProgram program = run.program();
            ChaosEngineGl.useProgram(program.id);
            if (program.primedFrame != frame) {
                program.primedFrame = frame;
                applyDrawUniforms(program, context, modelView, cameraBlockX, cameraBlockY, cameraBlockZ,
                        cameraFracX, cameraFracY, cameraFracZ);
            }
            if (program.mask != null) {
                ChaosEngineGl.activateTextureUnit(MASK_UNIT);
                ChaosEngineGl.bindTexture2D(resolveTextureId(program.mask));
            }
            ChaosEngineGl.activateTextureUnit(0);
            ChaosEngineGl.bindTexture2D(resolveTextureId(run.texture()));
            ChaosEngineGl.drawTriangleRunsIndirect(
                    (long) run.firstSlot() * COMMAND_BYTES, run.slotCount(), COMMAND_BYTES);
            renderType.clearRenderState();
        }
    }

    private static void applyDrawUniforms(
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
        ChaosEngineGl.uniformMatrix4(uniforms.projectionMatrix, context.projectionMatrix());
        ChaosEngineGl.uniformMatrix4(uniforms.modelViewMatrix, modelView);
        ChaosEngineGl.uniformInt3(uniforms.cameraBlock, cameraBlockX, cameraBlockY, cameraBlockZ);
        ChaosEngineGl.uniformFloat3(
                uniforms.cameraFrac, cameraFracX, cameraFracY, cameraFracZ);
        ChaosEngineGl.uniformFloat(uniforms.engineTime, ChaosEngineConfig.currentAnimationSeconds());
        ChaosEngineGl.uniformFloat(uniforms.partialTick, context.partialTick());
        ChaosEngineGl.uniformInt(uniforms.sampler0, 0);
        ChaosEngineGl.uniformInt(uniforms.sampler2, 2);
        ChaosEngineGl.uniformInt(uniforms.effectMask, MASK_UNIT);
        ChaosEngineGl.uniformInt(uniforms.hasEffectMask, program.mask != null ? 1 : 0);
        ChaosEngineGl.uniformFloat(uniforms.alphaCutoff, 0.1f);
        ChaosEngineGl.uniformFloat3(
                uniforms.light0Direction, LIGHT0_X, LIGHT0_Y, LIGHT0_Z);
        ChaosEngineGl.uniformFloat3(
                uniforms.light1Direction, LIGHT1_X, LIGHT1_Y, LIGHT1_Z);

        float[] fogColor = RenderSystem.getShaderFogColor();
        ChaosEngineGl.uniformFloat4(
                uniforms.fogColor, fogColor[0], fogColor[1], fogColor[2], fogColor[3]);
        ChaosEngineGl.uniformFloat(uniforms.fogStart, RenderSystem.getShaderFogStart());
        ChaosEngineGl.uniformFloat(uniforms.fogEnd, RenderSystem.getShaderFogEnd());
    }

    protected static int resolveTextureId(ResourceLocation texture) {
        return Minecraft.getInstance().getTextureManager().getTexture(texture).getId();
    }

    private void rebuildLayout() {
        int requiredCommandBytes = Math.max(1, this.slots.size()) * COMMAND_BYTES;
        if (this.commandMirror.capacity() < requiredCommandBytes) {
            MemoryUtil.memFree(this.commandMirror);
            this.commandMirror = MemoryUtil.memAlloc(requiredCommandBytes).order(ByteOrder.nativeOrder());
            ChaosEngineGl.deleteBuffer(this.commandBufferId);
            this.commandBufferId = ChaosEngineGl.createStorageBuffer(
                    requiredCommandBytes, ChaosEngineGl.BufferUsage.DYNAMIC);
        }

        int baseInstance = 0;
        for (int index = 0; index < this.slots.size(); index++) {
            DrawSlot slot = this.slots.get(index);
            slot.baseInstance = baseInstance;
            baseInstance += slot.instanceCount;

            int offset = index * COMMAND_BYTES;
            this.commandMirror.putInt(offset, slot.vertexCount);
            this.commandMirror.putInt(offset + 4, 0);
            this.commandMirror.putInt(offset + 8, slot.firstVertex);
            this.commandMirror.putInt(offset + 12, slot.baseInstance);
        }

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

        ChaosEngineGl.deleteBuffer(this.visibleBufferId);
        this.visibleBufferId = ChaosEngineGl.createStorageBuffer(
                (long) newCapacity * Integer.BYTES, ChaosEngineGl.BufferUsage.DYNAMIC);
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
        int slotCount = this.slots.size();
        for (int index = 0; index < slotCount; index++) {
            this.commandMirror.putInt(index * COMMAND_BYTES + 4, 0);
        }

        ByteBuffer slice = this.commandMirror.duplicate().order(ByteOrder.nativeOrder());
        slice.position(0).limit(slotCount * COMMAND_BYTES);
        ChaosEngineGl.uploadStorageRange(this.commandBufferId, 0L, slice);
    }

    @Override
    public void close() {
        storage().close();
        this.poseBank.close();
        if (this.arena != null) {
            this.arena.close();
        }
        ChaosEngineGl.deleteBuffer(this.commandBufferId);
        ChaosEngineGl.deleteBuffer(this.visibleBufferId);
        ChaosEngineGl.deleteProgram(this.cullProgram);
        for (DrawProgram program : this.effectPrograms.values()) {
            if (program != this.baseProgram) {
                ChaosEngineGl.deleteProgram(program.id);
            }
        }
        this.effectPrograms.clear();
        ChaosEngineGl.deleteProgram(this.baseProgram.id);
        if (this.commandMirror != null) {
            MemoryUtil.memFree(this.commandMirror);
            this.commandMirror = null;
        }
        MemoryUtil.memFree(this.planeScratch);
        this.slots.clear();
        this.slotsByModel.clear();
        this.drawRuns.clear();
    }

    /** Baked pose/bone fields of a draw slot, handed to a concrete table's {@code write} method. */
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

    /** A linked draw program and its uniform locations; one per shader effect plus the base. */
    protected static final class DrawProgram {
        private final int id;
        private final DrawUniforms uniforms;

        /** The effect's mask texture bound to {@link #MASK_UNIT}, or {@code null}. */
        private final @Nullable ResourceLocation mask;
        /** Last {@code drawFrame} its uniforms were set in; each program is primed once per frame. */
        private int primedFrame;

        private DrawProgram(int id, @Nullable ResourceLocation mask) {
            this.id = id;
            this.mask = mask;
            this.uniforms = new DrawUniforms(id);
        }
    }

    private static final class DrawSlot {
        private final ResourceLocation texture;
        private final RenderType renderType;
        private final DrawProgram program;
        private final int firstVertex;
        private final int vertexCount;
        private final int poseBase;
        private final int bucketCount;
        private final int boneCount;
        private final float boundingRadius;
        private int instanceCount;
        private int baseInstance;

        private DrawSlot(
                ResourceLocation texture,
                RenderType renderType,
                DrawProgram program,
                int firstVertex,
                int vertexCount,
                int poseBase,
                int bucketCount,
                int boneCount,
                float boundingRadius
        ) {
            this.texture = texture;
            this.renderType = renderType;
            this.program = program;
            this.firstVertex = firstVertex;
            this.vertexCount = vertexCount;
            this.poseBase = poseBase;
            this.bucketCount = bucketCount;
            this.boneCount = boneCount;
            this.boundingRadius = boundingRadius;
        }
    }

    private static final class CullUniforms {
        private final int instanceCount;
        private final int cameraBlock;
        private final int cameraFrac;
        private final int maxDistance;
        private final int frustumPlanes;

        private CullUniforms(int program) {
            this.instanceCount = ChaosEngineGl.uniformLocation(program, "InstanceCount");
            this.cameraBlock = ChaosEngineGl.uniformLocation(program, "CameraBlock");
            this.cameraFrac = ChaosEngineGl.uniformLocation(program, "CameraFrac");
            this.maxDistance = ChaosEngineGl.uniformLocation(program, "MaxDistance");
            this.frustumPlanes = ChaosEngineGl.uniformLocation(program, "FrustumPlanes");
        }
    }

    /**
     * {@code partialTick} is looked up on every draw program, block included. A shader that does not
     * declare the uniform (the block path has no tick-to-tick interpolation) resolves it to {@code -1},
     * and the OpenGL spec defines {@code glUniform*} on a {@code -1} location as a silent no-op - so one
     * shared uniform set covers both without a capability branch.
     */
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
        private final int light0Direction;
        private final int light1Direction;

        private DrawUniforms(int program) {
            this.projectionMatrix = ChaosEngineGl.uniformLocation(program, "ProjMat");
            this.modelViewMatrix = ChaosEngineGl.uniformLocation(program, "ModelViewMat");
            this.cameraBlock = ChaosEngineGl.uniformLocation(program, "CameraBlock");
            this.cameraFrac = ChaosEngineGl.uniformLocation(program, "CameraFrac");
            this.engineTime = ChaosEngineGl.uniformLocation(program, "EngineTime");
            this.partialTick = ChaosEngineGl.uniformLocation(program, "PartialTick");
            this.sampler0 = ChaosEngineGl.uniformLocation(program, "Sampler0");
            this.sampler2 = ChaosEngineGl.uniformLocation(program, "Sampler2");
            this.effectMask = ChaosEngineGl.uniformLocation(program, "ChaosEffectMask");
            this.hasEffectMask = ChaosEngineGl.uniformLocation(program, "ChaosEffectHasMask");
            this.fogColor = ChaosEngineGl.uniformLocation(program, "FogColor");
            this.fogStart = ChaosEngineGl.uniformLocation(program, "FogStart");
            this.fogEnd = ChaosEngineGl.uniformLocation(program, "FogEnd");
            this.alphaCutoff = ChaosEngineGl.uniformLocation(program, "AlphaCutoff");
            this.light0Direction = ChaosEngineGl.uniformLocation(program, "Light0Direction");
            this.light1Direction = ChaosEngineGl.uniformLocation(program, "Light1Direction");
        }
    }
}
