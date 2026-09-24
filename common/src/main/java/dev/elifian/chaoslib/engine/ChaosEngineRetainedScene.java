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

@ClientOnly
public abstract class ChaosEngineRetainedScene implements AutoCloseable {
    private static final int BINDING_INSTANCES = 0;
    private static final int BINDING_COMMANDS = 1;
    private static final int BINDING_VISIBLE = 2;
    private static final int BINDING_POSES = 4;
    private static final int BINDING_HIDDEN_SECTIONS = 5;

    private static final int COMMAND_BYTES = 5 * Integer.BYTES;
    private static final int LODS = ChaosEngineMeshArena.LOD_LEVELS;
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
    private final ChaosEngineSectionVisibility sectionVisibility = new ChaosEngineSectionVisibility();
    private final String drawVertexSource;
    private final String drawFragmentSource;
    private final DrawProgram baseProgram;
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

    protected abstract ChaosEngineInstanceStorage storage();

    protected boolean usesSectionVisibility() {
        return true;
    }


    protected void markOccupiedSections(ChaosEngineSectionVisibility visibility) {
    }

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

    protected final int baseInstanceOf(int drawSlot, int level) {
        DrawSlot slot = this.slots.get(drawSlot);
        return slot.baseInstance + level * slot.instanceCount;
    }

    protected static long commandOffset(int drawSlot, int level) {
        return (long) (drawSlot * LODS + level) * COMMAND_BYTES;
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
            float boundingRadius
    ) {
        ModelKey key = new ModelKey(model, clipName, texture, renderType, effect);
        Integer existing = this.slotsByModel.get(key);
        if (existing != null) {
            return existing;
        }

        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(model);
        ChaosEngineMeshArena.ArenaMesh arenaMesh = ensureArena(mesh).upload(mesh);
        int poseBase = this.poseBank.bake(mesh, model, animationData, clipName, DEFAULT_POSE_BUCKETS);
        int boneCount = mesh.getIndexedBones().size();
        int bucketCount = animationData != null && clipName != null && animationData.get(clipName) != null
                ? DEFAULT_POSE_BUCKETS
                : 1;

        DrawSlot slot = new DrawSlot(
                texture,
                renderType,
                programFor(effect),
                arenaMesh,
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
        uploadCommandTemplate();

        int cameraBlockX = (int) Math.floor(camera.getPosition().x);
        int cameraBlockY = (int) Math.floor(camera.getPosition().y);
        int cameraBlockZ = (int) Math.floor(camera.getPosition().z);
        float cameraFracX = (float) (camera.getPosition().x - cameraBlockX);
        float cameraFracY = (float) (camera.getPosition().y - cameraBlockY);
        float cameraFracZ = (float) (camera.getPosition().z - cameraBlockZ);

        Matrix4f viewMatrix = this.viewMatrixScratch
                .set(RenderSystem.getModelViewMatrix())
                .mul(context.poseStack().last().pose());
        this.combinedMatrix.set(context.projectionMatrix()).mul(viewMatrix);

        dispatchCull(cameraBlockX, cameraBlockY, cameraBlockZ,
                cameraFracX, cameraFracY, cameraFracZ);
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
        Minecraft minecraft = Minecraft.getInstance();
        if (!usesSectionVisibility()) {
            this.sectionVisibility.deactivate();
        } else if (this.sectionVisibility.begin(cameraBlockX + cameraFracX, cameraBlockZ + cameraFracZ,
                minecraft.level, maxRenderDistanceBlocks())) {
            markOccupiedSections(this.sectionVisibility);
        }
        ChaosEngineGl.useProgram(this.cullProgram);
        this.sectionVisibility.apply(BINDING_HIDDEN_SECTIONS, this.cullUniforms.sectionCullEnabled,
                this.cullUniforms.sectionGridOrigin, this.cullUniforms.sectionGridSize);
        ChaosEngineGl.uniformInt(this.cullUniforms.instanceCount, storage().getScanCount());
        ChaosEngineGl.uniformInt3(
                this.cullUniforms.cameraBlock, cameraBlockX, cameraBlockY, cameraBlockZ);
        ChaosEngineGl.uniformFloat3(
                this.cullUniforms.cameraFrac, cameraFracX, cameraFracY, cameraFracZ);
        float maxDistance = maxRenderDistanceBlocks();
        ChaosEngineGl.uniformFloat(this.cullUniforms.maxDistance, maxDistance);
        ChaosEngineGl.uniformFloat2(this.cullUniforms.lodDistances,
                maxDistance * ChaosEngineConfig.getLodDistanceFraction(1),
                maxDistance * ChaosEngineConfig.getLodDistanceFraction(2));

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
            RenderSystem.enableCull();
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
            ChaosEngineGl.drawElementRunsIndirect(
                    commandOffset(run.firstSlot(), 0), run.slotCount() * LODS, COMMAND_BYTES);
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
        int requiredCommandBytes = Math.max(1, this.slots.size()) * LODS * COMMAND_BYTES;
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
            baseInstance += slot.instanceCount * LODS;

            for (int level = 0; level < LODS; level++) {
                int offset = (int) commandOffset(index, level);
                this.commandMirror.putInt(offset, slot.mesh.indexCount(level));
                this.commandMirror.putInt(offset + 4, 0);
                this.commandMirror.putInt(offset + 8, slot.mesh.firstIndex());
                this.commandMirror.putInt(offset + 12, slot.mesh.baseVertex());
                this.commandMirror.putInt(offset + 16, slot.baseInstance + level * slot.instanceCount);
            }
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
        int commandCount = this.slots.size() * LODS;
        for (int index = 0; index < commandCount; index++) {
            this.commandMirror.putInt(index * COMMAND_BYTES + 4, 0);
        }

        ByteBuffer slice = this.commandMirror.duplicate().order(ByteOrder.nativeOrder());
        slice.position(0).limit(commandCount * COMMAND_BYTES);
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
        this.sectionVisibility.close();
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
        private final int id;
        private final DrawUniforms uniforms;

        private final @Nullable ResourceLocation mask;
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
        private final ChaosEngineMeshArena.ArenaMesh mesh;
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
                ChaosEngineMeshArena.ArenaMesh mesh,
                int poseBase,
                int bucketCount,
                int boneCount,
                float boundingRadius
        ) {
            this.texture = texture;
            this.renderType = renderType;
            this.program = program;
            this.mesh = mesh;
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
        private final int lodDistances;
        private final int frustumPlanes;
        private final int sectionCullEnabled;
        private final int sectionGridOrigin;
        private final int sectionGridSize;

        private CullUniforms(int program) {
            this.sectionCullEnabled = ChaosEngineGl.uniformLocation(program, "SectionCullEnabled");
            this.sectionGridOrigin = ChaosEngineGl.uniformLocation(program, "SectionGridOrigin");
            this.sectionGridSize = ChaosEngineGl.uniformLocation(program, "SectionGridSize");
            this.instanceCount = ChaosEngineGl.uniformLocation(program, "InstanceCount");
            this.cameraBlock = ChaosEngineGl.uniformLocation(program, "CameraBlock");
            this.cameraFrac = ChaosEngineGl.uniformLocation(program, "CameraFrac");
            this.maxDistance = ChaosEngineGl.uniformLocation(program, "MaxDistance");
            this.lodDistances = ChaosEngineGl.uniformLocation(program, "LodDistances");
            this.frustumPlanes = ChaosEngineGl.uniformLocation(program, "FrustumPlanes");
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
