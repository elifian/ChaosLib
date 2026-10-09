package dev.elifian.chaoslib.common.engine.block;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.api.render.ChaosShaderPackRenderer;
import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import dev.elifian.chaoslib.common.engine.ChaosEngineInstanceStorage;
import dev.elifian.chaoslib.common.engine.ChaosEngineMeshArena;
import dev.elifian.chaoslib.common.engine.ChaosEngineRetainedScene;
import dev.elifian.chaoslib.common.gpu.render.ChaosViewRotation;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

@ClientOnly
public final class ChaosEngineBlockScene extends ChaosEngineRetainedScene implements ChaosRetainedRenderBackend {
    private static final String CULL_SHADER = "assets/chaoslib/shaders/internal/engine/cull.comp";
    private static final String DRAW_VERTEX_SHADER = "assets/chaoslib/shaders/internal/engine/draw.vsh";
    private static final String DRAW_FRAGMENT_SHADER = "assets/chaoslib/shaders/internal/engine/draw.fsh";
    private static final int INITIAL_ARENA_VERTICES = 65536;
    private static final int INITIAL_POSE_BANK_CAPACITY = 4096;
    private static final Matrix4f TEXTURE_MATRIX_SCRATCH = new Matrix4f();

    private static final ChaosGpuRenderState CULL_STATE = ChaosGpuRenderState.create().cull();
    private static final ChaosGpuRenderState DEPTH_EQUAL_STATE =
            ChaosGpuRenderState.create().depthWrite(false).depthTestLessEqual();

    private final Map<Integer, EngineShaderUniforms> engineShaderUniforms = new HashMap<>();
    private final Map<ChaosGpuPipeline, EngineShaderUniforms> rendererProgramUniforms = new WeakHashMap<>();

    private final ChaosEngineBlockTable instances;
    private final ChaosGpuBindings bindings = new ChaosGpuBindings();
    private final ChaosGpuTexture instancesIntTextureId;
    private final ChaosGpuTexture instancesFloatTextureId;
    private final ChaosGpuTexture posesTextureId;
    private final ChaosGpuTexture visibleTextureId;

    public ChaosEngineBlockScene(int initialInstanceCapacity) {
        super(initialInstanceCapacity, INITIAL_ARENA_VERTICES, INITIAL_POSE_BANK_CAPACITY,
                CULL_SHADER, DRAW_VERTEX_SHADER, DRAW_FRAGMENT_SHADER);
        this.instances = new ChaosEngineBlockTable(initialInstanceCapacity);
        this.instancesIntTextureId = ChaosGpu.executor().createTextureBuffer(
                "ChaosEngineBlockScene.instancesInt", this.instances.getBufferId(), ChaosGpuTextureBufferFormat.RGBA32I);
        this.instancesFloatTextureId = ChaosGpu.executor().createTextureBuffer(
                "ChaosEngineBlockScene.instancesFloat", this.instances.getBufferId(), ChaosGpuTextureBufferFormat.RGBA32F);
        this.posesTextureId = ChaosGpu.executor().createTextureBuffer(
                "ChaosEngineBlockScene.poses", poseBank().getBufferId(), ChaosGpuTextureBufferFormat.RGBA32F);
        this.visibleTextureId = ChaosGpu.executor().createTextureBuffer(
                "ChaosEngineBlockScene.visible", visibleBufferId(), ChaosGpuTextureBufferFormat.R32I);
    }

    @Override
    protected ChaosEngineInstanceStorage storage() {
        return this.instances;
    }

    @Override
    protected boolean usesSectionVisibility() {
        return false;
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
        DrawSlotInfo info = drawSlotInfo(drawSlot);
        int instanceSlot = this.instances.allocate();
        int yawSteps = Math.round(yawDegrees / 90.0f);
        boolean aligned = Math.abs(yawDegrees - yawSteps * 90.0f) < 1.0e-3f;
        int flags = packFlags(yawSteps, aligned ? cullMask : 0, triggered, restingCycle);
        int faceLightWordA = packFaceLightWordA(faceLight);
        int faceLightWordB = packFaceLightWordB(faceLight);
        this.instances.write(
                instanceSlot,
                blockX,
                blockY,
                blockZ,
                drawSlot,
                offsetX,
                offsetY,
                offsetZ,
                info.boundingRadius(),
                info.poseBase(),
                info.bucketCount(),
                info.boneCount(),
                phaseSeconds,
                animationSpeed,
                tint,
                packedLight,
                flags,
                faceLightWordA,
                faceLightWordB,
                restingCycle,
                ChaosEngineBlockTable.packScaleAndYaw(scale, yawDegrees),
                effectX,
                effectY,
                effectZ,
                effectW);

        onInstanceAdded(drawSlot);
        return instanceSlot;
    }

    @Override
    public void retrigger(int instanceSlot, float targetCycle) {
        this.instances.retrigger(instanceSlot, ChaosEngineConfig.currentAnimationSeconds(), targetCycle);
    }
    @Override
    public float animationCycle(int instanceSlot) {
        return this.instances.animationCycle(instanceSlot, ChaosEngineConfig.currentAnimationSeconds());
    }


    static int packFlags(int yawSteps, int cullMask, boolean triggered, float targetCycle) {
        int flags = ChaosGpuLayout.BLOCK_FLAG_ACTIVE | ((yawSteps & 3) << 1) | ((cullMask & 0x3F) << 3);
        if (triggered) {
            flags |= ChaosGpuLayout.BLOCK_FLAG_ANIM_TRIGGERED | ChaosEngineBlockTable.packTarget(targetCycle);
        }
        return flags;
    }

    static int packFaceLightWordA(int[] faceLight) {
        return (faceLight[0] & 0xFF)
                | ((faceLight[1] & 0xFF) << 8)
                | ((faceLight[2] & 0xFF) << 16)
                | ((faceLight[3] & 0xFF) << 24);
    }

    static int packFaceLightWordB(int[] faceLight) {
        return (faceLight[4] & 0xFF) | ((faceLight[5] & 0xFF) << 8);
    }

    @Override
    protected void onVisibleBufferResized(ChaosGpuBuffer newVisibleBufferId) {
        ChaosGpu.executor().retargetTextureBuffer(
                this.visibleTextureId, newVisibleBufferId, ChaosGpuTextureBufferFormat.R32I);
    }

    @Override
    protected void onPoseBankReplaced(ChaosGpuBuffer newPoseBufferId) {
        ChaosGpu.executor().retargetTextureBuffer(
                this.posesTextureId, newPoseBufferId, ChaosGpuTextureBufferFormat.RGBA32F);
    }

    @Override
    protected float maxRenderDistanceBlocks() {
        return ChaosEngineConfig.getBlockRenderDistanceBlocks();
    }

    @Override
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
        ChaosShaderPackRenderer renderer = ChaosShaderPackRendering.activeRenderer();
        if (renderer != null) {
            if (!boundArena.supportsPackTextureView()) {
                return false;
            }
            drawWithRenderer(renderer, pass, context, modelView, boundArena,
                    cameraBlockX, cameraBlockY, cameraBlockZ, cameraFracX, cameraFracY, cameraFracZ);
            return true;
        }
        if (!IrisCompatInternal.isIrisShaderPackActive()
                || !boundArena.supportsPackTextureView()
                || !canDrawShaderPack()) {
            return false;
        }

        List<DrawRun> runs = drawRuns();
        int groupStart = 0;
        while (groupStart < runs.size()) {
            DrawRun first = runs.get(groupStart);
            RenderType renderType = IrisCompatInternal.wrapBlockEntityRenderLayer(first.renderType());
            ShaderInstance shader = Objects.requireNonNull(
                    IrisCompatInternal.getEngineShader(renderType), "preflighted engine shader");
            int stateKey = stateKeyIgnoringTexture(first);
            int groupEnd = groupStart + 1;
            while (groupEnd < runs.size()) {
                DrawRun candidate = runs.get(groupEnd);
                if (stateKey < 0 || stateKeyIgnoringTexture(candidate) != stateKey
                        || IrisCompatInternal.getEngineShader(
                                IrisCompatInternal.wrapBlockEntityRenderLayer(candidate.renderType())) != shader) {
                    break;
                }
                groupEnd++;
            }

            EngineShaderUniforms uniforms = this.engineShaderUniforms.computeIfAbsent(shader.getId(),
                    id -> new EngineShaderUniforms(ChaosGlInterop.wrapProgram(id, "ChaosEngineBlockScene.shaderPack")));

            renderType.setupRenderState();
            pass.setRenderState(CULL_STATE);
            setupShaderPackProgram(shader, context.projectionMatrix(), modelView);
            pass.setPipeline(uniforms.pipeline);
            shader.apply();
            if (writesDepth(first)) {
                drawDepthPrepass(pass, context, modelView, boundArena, groupStart, groupEnd,
                        cameraBlockX, cameraBlockY, cameraBlockZ, cameraFracX, cameraFracY, cameraFracZ);
                pass.setPipeline(uniforms.pipeline);
                shader.apply();
                pass.setRenderState(DEPTH_EQUAL_STATE);
            }

            bindEngineResources(pass, uniforms, boundArena,
                    cameraBlockX, cameraBlockY, cameraBlockZ, cameraFracX, cameraFracY, cameraFracZ);

            boundArena.bindPackLayout(pass);
            for (int runIndex = groupStart; runIndex < groupEnd; runIndex++) {
                DrawRun run = runs.get(runIndex);
                pass.bind(this.bindings.clear().texture2D(0, ChaosGpu.executor().minecraftTexture(run.texture())));
                drawRunInstances(pass, uniforms, run);
            }

            unbindEngineResources(pass);
            shader.clear();
            renderType.clearRenderState();
            groupStart = groupEnd;
        }
        return true;
    }

    private void drawWithRenderer(
            ChaosShaderPackRenderer renderer,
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
        for (DrawRun run : drawRuns()) {
            RenderType renderType = run.renderType();
            renderType.setupRenderState();
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) {
                setupShaderPackProgram(shader, context.projectionMatrix(), modelView);
            }
            ChaosGpuPipeline pipeline = renderer.bindRetainedProgram(pass);
            if (pipeline != null) {
                EngineShaderUniforms uniforms =
                        this.rendererProgramUniforms.computeIfAbsent(pipeline, EngineShaderUniforms::new);
                if (uniforms.supported()) {
                    bindEngineResources(pass, uniforms, boundArena,
                            cameraBlockX, cameraBlockY, cameraBlockZ, cameraFracX, cameraFracY, cameraFracZ);
                    boundArena.bindPackLayout(pass);
                    drawRunInstances(pass, uniforms, run);
                    unbindEngineResources(pass);
                }
                renderer.unbindRetainedProgram();
            }
            renderType.clearRenderState();
        }
    }

    private void bindEngineResources(
            ChaosGpuRenderPass pass,
            EngineShaderUniforms uniforms,
            ChaosEngineMeshArena boundArena,
            int cameraBlockX,
            int cameraBlockY,
            int cameraBlockZ,
            float cameraFracX,
            float cameraFracY,
            float cameraFracZ
    ) {
        pass.bind(this.bindings.clear()
                .textureBuffer(ChaosGpuLayout.UNIT_PACK_ENGINE_VERTEX_DATA, boundArena.getVertexDataTextureId())
                .textureBuffer(ChaosGpuLayout.UNIT_PACK_ENGINE_INSTANCES_INT, this.instancesIntTextureId)
                .textureBuffer(ChaosGpuLayout.UNIT_PACK_ENGINE_INSTANCES_FLOAT, this.instancesFloatTextureId)
                .textureBuffer(ChaosGpuLayout.UNIT_PACK_ENGINE_POSES, this.posesTextureId)
                .textureBuffer(ChaosGpuLayout.UNIT_PACK_ENGINE_VISIBLE, this.visibleTextureId));

        pass.uniformInt(uniforms.vertexDataSampler, ChaosGpuLayout.UNIT_PACK_ENGINE_VERTEX_DATA);
        pass.uniformInt(uniforms.instancesIntSampler, ChaosGpuLayout.UNIT_PACK_ENGINE_INSTANCES_INT);
        pass.uniformInt(uniforms.instancesFloatSampler, ChaosGpuLayout.UNIT_PACK_ENGINE_INSTANCES_FLOAT);
        pass.uniformInt(uniforms.posesSampler, ChaosGpuLayout.UNIT_PACK_ENGINE_POSES);
        pass.uniformInt(uniforms.visibleSampler, ChaosGpuLayout.UNIT_PACK_ENGINE_VISIBLE);
        pass.uniformInt(uniforms.vertexStrideInts, boundArena.getVertexStrideInts());
        pass.uniformInt(uniforms.boneOffsetInts, ChaosGpuLayout.MESH_VERTEX_BONE_INDEX_OFFSET / Integer.BYTES);
        pass.uniformInt3(uniforms.cameraBlock, cameraBlockX, cameraBlockY, cameraBlockZ);
        pass.uniformFloat3(uniforms.cameraFrac, cameraFracX, cameraFracY, cameraFracZ);
        pass.uniformFloat(uniforms.engineTime, ChaosEngineConfig.currentAnimationSeconds());
    }

    private void unbindEngineResources(ChaosGpuRenderPass pass) {
        pass.bind(this.bindings.clear()
                .textureBuffer(ChaosGpuLayout.UNIT_PACK_ENGINE_VERTEX_DATA, null)
                .textureBuffer(ChaosGpuLayout.UNIT_PACK_ENGINE_INSTANCES_INT, null)
                .textureBuffer(ChaosGpuLayout.UNIT_PACK_ENGINE_INSTANCES_FLOAT, null)
                .textureBuffer(ChaosGpuLayout.UNIT_PACK_ENGINE_POSES, null)
                .textureBuffer(ChaosGpuLayout.UNIT_PACK_ENGINE_VISIBLE, null));
    }

    private void drawRunInstances(ChaosGpuRenderPass pass, EngineShaderUniforms uniforms, DrawRun run) {
        if (uniforms.readsBaseInstance()) {
            pass.multiDrawIndexedIndirect(commandOffset(run.firstSlot(), 0), run.slotCount() * ChaosGpuLayout.MESH_LANES,
                    ChaosGpuLayout.INDIRECT_COMMAND_BYTES);
            return;
        }
        for (int offset = 0; offset < run.slotCount(); offset++) {
            int slotIndex = run.firstSlot() + offset;
            for (int lane = 0; lane < ChaosGpuLayout.MESH_LANES; lane++) {
                pass.uniformInt(uniforms.instanceBase, baseInstanceOf(slotIndex, lane));
                pass.drawIndexedIndirect(commandOffset(slotIndex, lane));
            }
        }
    }

    private static int stateKeyIgnoringTexture(DrawRun run) {
        RenderType renderType = run.renderType();
        ResourceLocation texture = run.texture();
        if (renderType == RenderType.entityCutout(texture)) {
            return 0;
        }
        if (renderType == RenderType.entityCutoutNoCull(texture)) {
            return 1;
        }
        if (renderType == RenderType.entityTranslucent(texture)) {
            return 2;
        }
        return -1;
    }

    private boolean canDrawShaderPack() {
        for (DrawRun run : drawRuns()) {
            RenderType renderType = IrisCompatInternal.wrapBlockEntityRenderLayer(run.renderType());
            ShaderInstance shader = IrisCompatInternal.getEngineShader(renderType);
            if (shader == null) {
                return false;
            }
            EngineShaderUniforms uniforms = this.engineShaderUniforms.computeIfAbsent(shader.getId(),
                    id -> new EngineShaderUniforms(ChaosGlInterop.wrapProgram(id, "ChaosEngineBlockScene.shaderPack")));
            if (!uniforms.supported()) {
                return false;
            }
        }
        return true;
    }

    private static void setupShaderPackProgram(
            ShaderInstance shader, Matrix4f projectionMatrix, Matrix4f modelViewMatrix) {
        ChaosGpuHostGlobals host = ChaosGpu.executor().hostGlobals();
        for (int unit = 0; unit < ChaosGpuLayout.HOST_SAMPLER_COUNT; unit++) {
            shader.setSampler("Sampler" + unit, ChaosGlInterop.id(host.shaderTexture(unit)));
        }
        if (shader.MODEL_VIEW_MATRIX != null) {
            shader.MODEL_VIEW_MATRIX.set(modelViewMatrix);
        }
        if (shader.PROJECTION_MATRIX != null) {
            shader.PROJECTION_MATRIX.set(projectionMatrix);
        }
        ChaosViewRotation.apply(shader);
        if (shader.TEXTURE_MATRIX != null) {
            shader.TEXTURE_MATRIX.set(TEXTURE_MATRIX_SCRATCH.set(host.textureMatrix()));
        }
        if (shader.COLOR_MODULATOR != null) {
            float[] color = host.shaderColor();
            shader.COLOR_MODULATOR.set(color[0], color[1], color[2], color[3]);
        }
        RenderSystem.setupShaderLights(shader);
        if (shader.FOG_START != null) {
            shader.FOG_START.set(host.fogStart());
        }
        if (shader.FOG_END != null) {
            shader.FOG_END.set(host.fogEnd());
        }
        if (shader.FOG_COLOR != null) {
            shader.FOG_COLOR.set(host.fogColor());
        }
        if (shader.FOG_SHAPE != null) {
            shader.FOG_SHAPE.set(host.fogShape());
        }
        if (shader.SCREEN_SIZE != null) {
            Minecraft client = Minecraft.getInstance();
            shader.SCREEN_SIZE.set(client.getWindow().getWidth(), client.getWindow().getHeight());
        }
        if (shader.GAME_TIME != null) {
            shader.GAME_TIME.set(host.gameTime());
        }
        if (shader.LINE_WIDTH != null) {
            shader.LINE_WIDTH.set(host.lineWidth());
        }
        if (shader.CHUNK_OFFSET != null) {
            shader.CHUNK_OFFSET.set(0.0f, 0.0f, 0.0f);
        }
    }

    @Override
    public void close() {
        super.close();
        this.instancesIntTextureId.close();
        this.instancesFloatTextureId.close();
        this.posesTextureId.close();
        this.visibleTextureId.close();
        this.engineShaderUniforms.clear();
        this.rendererProgramUniforms.clear();
    }

    private static final class EngineShaderUniforms {
        private final ChaosGpuPipeline pipeline;
        private final int vertexDataSampler;
        private final int instancesIntSampler;
        private final int instancesFloatSampler;
        private final int posesSampler;
        private final int visibleSampler;
        private final int instanceBase;
        private final int vertexStrideInts;
        private final int boneOffsetInts;
        private final int cameraBlock;
        private final int cameraFrac;
        private final int engineTime;

        private EngineShaderUniforms(ChaosGpuPipeline pipeline) {
            this.pipeline = pipeline;
            this.vertexDataSampler = this.pipeline.uniform("chaos_EngineVertexData");
            this.instancesIntSampler = this.pipeline.uniform("chaos_EngineInstancesI");
            this.instancesFloatSampler = this.pipeline.uniform("chaos_EngineInstancesF");
            this.posesSampler = this.pipeline.uniform("chaos_EnginePoses");
            this.visibleSampler = this.pipeline.uniform("chaos_EngineVisible");
            this.instanceBase = this.pipeline.uniform("chaos_EngineInstanceBase");
            this.vertexStrideInts = this.pipeline.uniform("chaos_EngineVertexStrideInts");
            this.boneOffsetInts = this.pipeline.uniform("chaos_EngineBoneOffsetInts");
            this.cameraBlock = this.pipeline.uniform("chaos_EngineCameraBlock");
            this.cameraFrac = this.pipeline.uniform("chaos_EngineCameraFrac");
            this.engineTime = this.pipeline.uniform("chaos_EngineTime");
        }

        private boolean supported() {
            return this.vertexDataSampler >= 0
                    && this.instancesIntSampler >= 0
                    && this.instancesFloatSampler >= 0
                    && this.posesSampler >= 0
                    && this.visibleSampler >= 0
                    && this.vertexStrideInts >= 0
                    && this.boneOffsetInts >= 0
                    && this.cameraBlock >= 0
                    && this.cameraFrac >= 0
                    && this.engineTime >= 0;
        }

        private boolean readsBaseInstance() {
            return this.instanceBase < 0;
        }
    }
}
