package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import dev.elifian.chaoslib.common.engine.ChaosEngineInstanceStorage;
import dev.elifian.chaoslib.common.engine.ChaosEngineMeshArena;
import dev.elifian.chaoslib.common.engine.ChaosEngineRetainedScene;
import dev.elifian.chaoslib.common.engine.ChaosEngineSpaces;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.Arrays;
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

    private static final ChaosGpuRenderState CULL_STATE = ChaosGpuRenderState.create().cull();
    private static final ChaosGpuRenderState DEPTH_EQUAL_STATE =
            ChaosGpuRenderState.create().depthWrite(false).depthTestLessEqual();

    private final Map<Integer, ChaosGpuPipeline> irisPipelines = new HashMap<>();

    private final ChaosEngineBlockTable instances;
    private final ChaosEngineSpaces spaces = new ChaosEngineSpaces();
    private int[] instanceSpaces = new int[256];
    private final ChaosGpuBindings bindings = new ChaosGpuBindings();

    public ChaosEngineBlockScene(int initialInstanceCapacity) {
        super(initialInstanceCapacity, INITIAL_ARENA_VERTICES, INITIAL_POSE_BANK_CAPACITY,
                CULL_SHADER, DRAW_VERTEX_SHADER, DRAW_FRAGMENT_SHADER);
        this.instances = new ChaosEngineBlockTable(initialInstanceCapacity);
    }

    @Override
    protected ChaosEngineInstanceStorage storage() {
        return this.instances;
    }

    @Override
    protected ChaosEngineSpaces spaces() {
        return this.spaces;
    }

    @Override
    protected void onInstanceRemoved(int instanceSlot) {
        if (instanceSlot < this.instanceSpaces.length) {
            this.spaces.release(this.instanceSpaces[instanceSlot]);
            this.instanceSpaces[instanceSlot] = ChaosEngineSpaces.WORLD;
        }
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
        int space = this.spaces.acquire(Minecraft.getInstance().level, blockX, blockY, blockZ);
        if (instanceSlot >= this.instanceSpaces.length) {
            this.instanceSpaces = Arrays.copyOf(this.instanceSpaces, Math.max(instanceSlot + 1,
                    this.instanceSpaces.length * 2));
        }
        this.instanceSpaces[instanceSlot] = space;
        int faceLightWordB = packFaceLightWordB(faceLight) | space << ChaosGpuLayout.BLOCK_SPACE_SHIFT;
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
        if (super.tryDrawShaderPack(pass, context, modelView, boundArena,
                cameraBlockX, cameraBlockY, cameraBlockZ, cameraFracX, cameraFracY, cameraFracZ)) {
            return true;
        }
        if (ChaosShaderPackRendering.activeRenderer() != null
                || !IrisCompatInternal.isIrisShaderPackActive()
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

            ChaosGpuPipeline pipeline = irisPipeline(shader);
            PackUniforms uniforms = packUniforms(pipeline);

            renderType.setupRenderState();
            pass.setRenderState(CULL_STATE);
            ChaosShaderPackRendering.writeVanillaUniforms(shader, context.projectionMatrix(), modelView);
            pass.setPipeline(pipeline);
            shader.apply();
            if (writesDepth(first)) {
                drawDepthPrepass(pass, context, modelView, boundArena, groupStart, groupEnd,
                        cameraBlockX, cameraBlockY, cameraBlockZ, cameraFracX, cameraFracY, cameraFracZ);
                pass.setPipeline(pipeline);
                shader.apply();
                pass.setRenderState(DEPTH_EQUAL_STATE);
            }

            bindPackResources(pass, uniforms, boundArena, context.partialTick());

            boundArena.bindPackLayout(pass);
            for (int runIndex = groupStart; runIndex < groupEnd; runIndex++) {
                DrawRun run = runs.get(runIndex);
                pass.bind(this.bindings.clear().texture2D(0, ChaosGpu.executor().minecraftTexture(run.texture())));
                drawPackRun(pass, uniforms, run);
            }

            unbindPackResources(pass);
            shader.clear();
            renderType.clearRenderState();
            groupStart = groupEnd;
        }
        return true;
    }

    private ChaosGpuPipeline irisPipeline(ShaderInstance shader) {
        return this.irisPipelines.computeIfAbsent(shader.getId(),
                id -> ChaosGlInterop.wrapProgram(id, "ChaosEngineBlockScene.shaderPack"));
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
            if (!packUniforms(irisPipeline(shader)).supported()) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void onCleared() {
        this.spaces.clear();
        Arrays.fill(this.instanceSpaces, ChaosEngineSpaces.WORLD);
    }

    @Override
    public void close() {
        super.close();
        this.irisPipelines.clear();
    }
}
