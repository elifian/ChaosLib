package dev.elifian.chaoslib.engine.block;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.engine.ChaosEngine;
import dev.elifian.chaoslib.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.engine.ChaosEngineGl;
import dev.elifian.chaoslib.engine.ChaosEngineInstanceStorage;
import dev.elifian.chaoslib.engine.ChaosEngineMeshArena;
import dev.elifian.chaoslib.engine.ChaosEngineRetainedScene;
import dev.elifian.chaoslib.gpu.render.ChaosViewRotation;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@ClientOnly
public final class ChaosEngineBlockScene extends ChaosEngineRetainedScene implements ChaosRetainedRenderBackend {
    private static final String CULL_SHADER = "assets/chaoslib/shaders/internal/engine/cull.comp";
    private static final String DRAW_VERTEX_SHADER = "assets/chaoslib/shaders/internal/engine/draw.vsh";
    private static final String DRAW_FRAGMENT_SHADER = "assets/chaoslib/shaders/internal/engine/draw.fsh";
    private static final int INITIAL_ARENA_VERTICES = 65536;
    private static final int INITIAL_POSE_BANK_CAPACITY = 4096;

    private static final int PACK_VERTEX_DATA_UNIT = 20;
    private static final int PACK_INSTANCES_INT_UNIT = 21;
    private static final int PACK_INSTANCES_FLOAT_UNIT = 22;
    private static final int PACK_POSES_UNIT = 23;
    private static final int PACK_VISIBLE_UNIT = 24;

    private final Map<Integer, EngineShaderUniforms> engineShaderUniforms = new HashMap<>();

    private final ChaosEngineBlockTable instances;
    private final int instancesIntTextureId;
    private final int instancesFloatTextureId;
    private final int posesTextureId;
    private int visibleTextureId;

    public ChaosEngineBlockScene(int initialInstanceCapacity) {
        super(initialInstanceCapacity, INITIAL_ARENA_VERTICES, INITIAL_POSE_BANK_CAPACITY,
                CULL_SHADER, DRAW_VERTEX_SHADER, DRAW_FRAGMENT_SHADER);
        this.instances = new ChaosEngineBlockTable(initialInstanceCapacity);
        this.instancesIntTextureId = ChaosEngineGl.createTextureBuffer(
                this.instances.getBufferId(), ChaosEngineGl.TextureBufferFormat.INT4);
        this.instancesFloatTextureId = ChaosEngineGl.createTextureBuffer(
                this.instances.getBufferId(), ChaosEngineGl.TextureBufferFormat.FLOAT4);
        this.posesTextureId = ChaosEngineGl.createTextureBuffer(
                poseBank().getBufferId(), ChaosEngineGl.TextureBufferFormat.FLOAT4);
        this.visibleTextureId = ChaosEngineGl.createTextureBuffer(
                visibleBufferId(), ChaosEngineGl.TextureBufferFormat.SIGNED_INT);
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
            int yawSteps,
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
        int flags = packFlags(yawSteps, cullMask, triggered, restingCycle >= 0.5f);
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
                scale,
                effectX,
                effectY,
                effectZ,
                effectW);

        onInstanceAdded(drawSlot);
        return instanceSlot;
    }

    @Override
    public void retrigger(int instanceSlot, boolean targetOpen) {
        this.instances.retrigger(instanceSlot, ChaosEngineConfig.currentAnimationSeconds(), targetOpen);
    }

    static int packFlags(int yawSteps, int cullMask, boolean triggered, boolean targetOpen) {
        int flags = ChaosEngineBlockTable.FLAG_ACTIVE | ((yawSteps & 3) << 1) | ((cullMask & 0x3F) << 3);
        if (triggered) {
            flags |= ChaosEngineBlockTable.FLAG_ANIM_TRIGGERED;
            if (targetOpen) {
                flags |= ChaosEngineBlockTable.FLAG_ANIM_TARGET_OPEN;
            }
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
    protected void onVisibleBufferResized(int newVisibleBufferId) {
        ChaosEngineGl.retargetTextureBuffer(
                this.visibleTextureId, newVisibleBufferId, ChaosEngineGl.TextureBufferFormat.SIGNED_INT);
    }

    @Override
    protected float maxRenderDistanceBlocks() {
        return ChaosEngineConfig.getBlockRenderDistanceBlocks();
    }

    @Override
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

            renderType.setupRenderState();
            RenderSystem.enableCull();
            setupShaderPackProgram(shader, context.projectionMatrix(), modelView);
            ChaosEngineGl.useProgram(shader.getId());
            shader.apply();

            EngineShaderUniforms uniforms =
                    this.engineShaderUniforms.computeIfAbsent(shader.getId(), EngineShaderUniforms::new);

            ChaosEngineGl.bindTextureBuffer(PACK_VERTEX_DATA_UNIT, boundArena.getVertexDataTextureId());
            ChaosEngineGl.bindTextureBuffer(PACK_INSTANCES_INT_UNIT, this.instancesIntTextureId);
            ChaosEngineGl.bindTextureBuffer(PACK_INSTANCES_FLOAT_UNIT, this.instancesFloatTextureId);
            ChaosEngineGl.bindTextureBuffer(PACK_POSES_UNIT, this.posesTextureId);
            ChaosEngineGl.bindTextureBuffer(PACK_VISIBLE_UNIT, this.visibleTextureId);

            ChaosEngineGl.uniformInt(uniforms.vertexDataSampler, PACK_VERTEX_DATA_UNIT);
            ChaosEngineGl.uniformInt(uniforms.instancesIntSampler, PACK_INSTANCES_INT_UNIT);
            ChaosEngineGl.uniformInt(uniforms.instancesFloatSampler, PACK_INSTANCES_FLOAT_UNIT);
            ChaosEngineGl.uniformInt(uniforms.posesSampler, PACK_POSES_UNIT);
            ChaosEngineGl.uniformInt(uniforms.visibleSampler, PACK_VISIBLE_UNIT);
            ChaosEngineGl.uniformInt(uniforms.vertexStrideInts, boundArena.getVertexStrideInts());
            ChaosEngineGl.uniformInt(
                    uniforms.boneOffsetInts, ChaosEngineMeshArena.BONE_INDEX_OFFSET / Integer.BYTES);
            ChaosEngineGl.uniformInt3(uniforms.cameraBlock, cameraBlockX, cameraBlockY, cameraBlockZ);
            ChaosEngineGl.uniformFloat3(uniforms.cameraFrac, cameraFracX, cameraFracY, cameraFracZ);
            ChaosEngineGl.uniformFloat(uniforms.engineTime, ChaosEngineConfig.currentAnimationSeconds());

            boundArena.bindPackLayout();
            for (int runIndex = groupStart; runIndex < groupEnd; runIndex++) {
                DrawRun run = runs.get(runIndex);
                ChaosEngineGl.activateTextureUnit(0);
                ChaosEngineGl.bindTexture2D(resolveTextureId(run.texture()));
                for (int offset = 0; offset < run.slotCount(); offset++) {
                    int slotIndex = run.firstSlot() + offset;
                    for (int level = 0; level < ChaosEngineMeshArena.LOD_LEVELS; level++) {
                        ChaosEngineGl.uniformInt(uniforms.instanceBase, baseInstanceOf(slotIndex, level));
                        ChaosEngineGl.drawElementsIndirect(commandOffset(slotIndex, level));
                    }
                }
            }

            ChaosEngineGl.unbindTextureBuffer(PACK_VERTEX_DATA_UNIT);
            ChaosEngineGl.unbindTextureBuffer(PACK_INSTANCES_INT_UNIT);
            ChaosEngineGl.unbindTextureBuffer(PACK_INSTANCES_FLOAT_UNIT);
            ChaosEngineGl.unbindTextureBuffer(PACK_POSES_UNIT);
            ChaosEngineGl.unbindTextureBuffer(PACK_VISIBLE_UNIT);
            shader.clear();
            renderType.clearRenderState();
            groupStart = groupEnd;
        }
        ChaosEngineGl.activateTextureUnit(0);
        return true;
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
            EngineShaderUniforms uniforms =
                    this.engineShaderUniforms.computeIfAbsent(shader.getId(), EngineShaderUniforms::new);
            if (!uniforms.supported()) {
                return false;
            }
        }
        return true;
    }

    private static void setupShaderPackProgram(
            ShaderInstance shader, Matrix4f projectionMatrix, Matrix4f modelViewMatrix) {
        for (int unit = 0; unit < 12; unit++) {
            shader.setSampler("Sampler" + unit, RenderSystem.getShaderTexture(unit));
        }
        if (shader.MODEL_VIEW_MATRIX != null) {
            shader.MODEL_VIEW_MATRIX.set(modelViewMatrix);
        }
        if (shader.PROJECTION_MATRIX != null) {
            shader.PROJECTION_MATRIX.set(projectionMatrix);
        }
        ChaosViewRotation.apply(shader);
        if (shader.TEXTURE_MATRIX != null) {
            shader.TEXTURE_MATRIX.set(RenderSystem.getTextureMatrix());
        }
        if (shader.COLOR_MODULATOR != null) {
            float[] color = RenderSystem.getShaderColor();
            shader.COLOR_MODULATOR.set(color[0], color[1], color[2], color[3]);
        }
        RenderSystem.setupShaderLights(shader);
        if (shader.FOG_START != null) {
            shader.FOG_START.set(RenderSystem.getShaderFogStart());
        }
        if (shader.FOG_END != null) {
            shader.FOG_END.set(RenderSystem.getShaderFogEnd());
        }
        if (shader.FOG_COLOR != null) {
            shader.FOG_COLOR.set(RenderSystem.getShaderFogColor());
        }
        if (shader.FOG_SHAPE != null) {
            shader.FOG_SHAPE.set(RenderSystem.getShaderFogShape().getIndex());
        }
        if (shader.SCREEN_SIZE != null) {
            Minecraft client = Minecraft.getInstance();
            shader.SCREEN_SIZE.set(client.getWindow().getWidth(), client.getWindow().getHeight());
        }
        if (shader.GAME_TIME != null) {
            shader.GAME_TIME.set(RenderSystem.getShaderGameTime());
        }
        if (shader.LINE_WIDTH != null) {
            shader.LINE_WIDTH.set(RenderSystem.getShaderLineWidth());
        }
        if (shader.CHUNK_OFFSET != null) {
            shader.CHUNK_OFFSET.set(0.0f, 0.0f, 0.0f);
        }
    }

    @Override
    public void close() {
        super.close();
        ChaosEngineGl.deleteTexture(this.instancesIntTextureId);
        ChaosEngineGl.deleteTexture(this.instancesFloatTextureId);
        ChaosEngineGl.deleteTexture(this.posesTextureId);
        ChaosEngineGl.deleteTexture(this.visibleTextureId);
        this.engineShaderUniforms.clear();
    }

    private static final class EngineShaderUniforms {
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

        private EngineShaderUniforms(int programId) {
            this.vertexDataSampler = ChaosEngineGl.uniformLocation(programId, "chaos_EngineVertexData");
            this.instancesIntSampler = ChaosEngineGl.uniformLocation(programId, "chaos_EngineInstancesI");
            this.instancesFloatSampler = ChaosEngineGl.uniformLocation(programId, "chaos_EngineInstancesF");
            this.posesSampler = ChaosEngineGl.uniformLocation(programId, "chaos_EnginePoses");
            this.visibleSampler = ChaosEngineGl.uniformLocation(programId, "chaos_EngineVisible");
            this.instanceBase = ChaosEngineGl.uniformLocation(programId, "chaos_EngineInstanceBase");
            this.vertexStrideInts = ChaosEngineGl.uniformLocation(programId, "chaos_EngineVertexStrideInts");
            this.boneOffsetInts = ChaosEngineGl.uniformLocation(programId, "chaos_EngineBoneOffsetInts");
            this.cameraBlock = ChaosEngineGl.uniformLocation(programId, "chaos_EngineCameraBlock");
            this.cameraFrac = ChaosEngineGl.uniformLocation(programId, "chaos_EngineCameraFrac");
            this.engineTime = ChaosEngineGl.uniformLocation(programId, "chaos_EngineTime");
        }

        private boolean supported() {
            return this.vertexDataSampler >= 0
                    && this.instancesIntSampler >= 0
                    && this.instancesFloatSampler >= 0
                    && this.posesSampler >= 0
                    && this.visibleSampler >= 0
                    && this.instanceBase >= 0
                    && this.vertexStrideInts >= 0
                    && this.boneOffsetInts >= 0
                    && this.cameraBlock >= 0
                    && this.cameraFrac >= 0
                    && this.engineTime >= 0;
        }
    }
}
