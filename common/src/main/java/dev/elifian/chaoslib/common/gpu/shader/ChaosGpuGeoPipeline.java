//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.gpu.shader;

import dev.elifian.chaoslib.common.api.render.ChaosRetainedRenderSettings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBlend;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import dev.elifian.chaoslib.common.gpu.render.ChaosSunDirection;
import dev.elifian.chaoslib.common.gpu.render.ChaosViewRotation;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

@ClientOnly
public final class ChaosGpuGeoPipeline {
    public static final ChaosGpuRenderState OPAQUE_STATE = ChaosGpuRenderState.create().depthTestLessEqual()
            .depthWrite(true)
            .colorWrite(true)
            .cullMode(ChaosGpuRenderState.CullMode.NONE)
            .polygonOffset(0.0f, 0.0f)
            .blend(ChaosGpuBlend.OFF);

    private static final String[] SAMPLER_NAMES = {"Sampler0", "Sampler1", "Sampler2", "BonePoseSampler", "EmissiveBoneMaskSampler", "BoneLightSampler", "BlockLightVolumeSampler", "SkyLightVolumeSampler", "InstanceMatrixSampler", "InstanceColorSampler", "InstancePackedLightSampler", "InstanceEmissiveStrengthSampler", "InstancePoseBaseSampler", "InstanceEmissiveBaseSampler", "InstanceLightBaseSampler"};
    private static final int[] SAMPLER_UNITS = {ChaosGpuLayout.UNIT_MAIN, ChaosGpuLayout.UNIT_OVERLAY, ChaosGpuLayout.UNIT_LIGHTMAP, ChaosGpuLayout.UNIT_BONE_POSES, ChaosGpuLayout.UNIT_EMISSIVE_MASK, ChaosGpuLayout.UNIT_BONE_LIGHT, ChaosGpuLayout.UNIT_BLOCK_LIGHT_VOLUME, ChaosGpuLayout.UNIT_SKY_LIGHT_VOLUME, ChaosGpuLayout.UNIT_INSTANCE_MATRIX, ChaosGpuLayout.UNIT_INSTANCE_COLOR, ChaosGpuLayout.UNIT_INSTANCE_PACKED_LIGHT, ChaosGpuLayout.UNIT_INSTANCE_EMISSIVE_STRENGTH, ChaosGpuLayout.UNIT_INSTANCE_POSE_BASE, ChaosGpuLayout.UNIT_INSTANCE_EMISSIVE_BASE, ChaosGpuLayout.UNIT_INSTANCE_LIGHT_BASE};
    private static final Matrix4f INVERSE_VIEW_ROTATION = new Matrix4f();
    private static final ChaosGpuBindings TEXTURE_BINDINGS = new ChaosGpuBindings();

    private final ChaosGpuPipeline pipeline;
    private final int[] samplers = new int[SAMPLER_NAMES.length];
    private final int modelView;
    private final int projection;
    private final int inverseViewRotation;
    private final int textureMatrix;
    private final int colorModulator;
    private final int light1Direction;
    private final int sunDirection;
    private final int fogStart;
    private final int fogEnd;
    private final int fogColor;
    private final int lightUv;
    private final int useBoneLightSampler;
    private final int useWorldLightVolume;
    private final int boneCount;
    private final int boneDataResolved;
    private final int bonePoseBase;
    private final int useEmissiveLayer;
    private final int emissiveStrength;
    private final int instanceBase;

    private ChaosGpuGeoPipeline(ChaosGpuPipeline pipeline) {
        this.pipeline = pipeline;
        for (int i = 0; i < SAMPLER_NAMES.length; i++) this.samplers[i] = pipeline.uniform(SAMPLER_NAMES[i]);
        this.modelView = pipeline.uniform("ModelViewMat");
        this.projection = pipeline.uniform("ProjMat");
        this.inverseViewRotation = pipeline.uniform("IViewRotMat");
        this.textureMatrix = pipeline.uniform("TextureMat");
        this.colorModulator = pipeline.uniform("ColorModulator");
        this.light1Direction = pipeline.uniform("Light1Direction");
        this.sunDirection = pipeline.uniform("SunDirection");
        this.fogStart = pipeline.uniform("FogStart");
        this.fogEnd = pipeline.uniform("FogEnd");
        this.fogColor = pipeline.uniform("FogColor");
        this.lightUv = pipeline.uniform("LightUV");
        this.useBoneLightSampler = pipeline.uniform("UseBoneLightSampler");
        this.useWorldLightVolume = pipeline.uniform("UseWorldLightVolume");
        this.boneCount = pipeline.uniform("BoneCount");
        this.boneDataResolved = pipeline.uniform("BoneDataResolved");
        this.bonePoseBase = pipeline.uniform("BonePoseBase");
        this.useEmissiveLayer = pipeline.uniform("UseEmissiveLayer");
        this.emissiveStrength = pipeline.uniform("EmissiveStrength");
        this.instanceBase = pipeline.uniform("ChaosInstanceBase");
    }

    static ChaosGpuGeoPipeline create(String label, String vertexShader, String fragmentShader) {
        ChaosGpuPipeline pipeline = ChaosGpu.executor().createPipeline(ChaosGpuPipelineDescriptor.draw(label, ChaosGpuShaderSource.resource(vertexShader), ChaosGpuShaderSource.resource(fragmentShader)).renderState(OPAQUE_STATE));
        return new ChaosGpuGeoPipeline(pipeline);
    }

    void close() {
        this.pipeline.close();
    }

    public ChaosGpuRenderPass begin(String label, ChaosGpuRenderState state, Matrix4fc projectionMatrix, Matrix4fc textureMatrixValue) {
        ChaosGpuExecutor executor = ChaosGpu.executor();
        ChaosGpuRenderPass pass = executor.beginRenderPass(label);
        pass.setRenderTarget(executor.mainRenderTarget());
        pass.setPipeline(this.pipeline);
        pass.setRenderState(state);
        for (int i = 0; i < SAMPLER_UNITS.length; i++) pass.uniformInt(this.samplers[i], SAMPLER_UNITS[i]);

        ChaosGpuHostGlobals host = executor.hostGlobals();
        pass.uniformMatrix4(this.projection, projectionMatrix);
        pass.uniformMatrix4(this.inverseViewRotation, INVERSE_VIEW_ROTATION.set(ChaosViewRotation.inverseViewRotationMatrix()));
        pass.uniformMatrix4(this.textureMatrix, textureMatrixValue);
        pass.uniformFloat(this.fogStart, host.fogStart());
        pass.uniformFloat(this.fogEnd, host.fogEnd());
        float[] fog = host.fogColor();
        pass.uniformFloat4(this.fogColor, fog[0], fog[1], fog[2], fog[3]);
        ChaosRetainedRenderSettings settings = ChaosRetainedRenderSettings.get();
        pass.uniformFloat3(this.light1Direction, settings.light1X(), settings.light1Y(), settings.light1Z());
        Minecraft client = Minecraft.getInstance();
        if (client.level != null) {
            Vec3 sun = ChaosSunDirection.current(client);
            pass.uniformFloat3(this.sunDirection, (float) sun.x, (float) sun.y, (float) sun.z);
        }
        return pass;
    }

    public void bindTextures(ChaosGpuRenderPass pass, Identifier texture, Identifier emissiveTexture) {
        ChaosGpuExecutor executor = ChaosGpu.executor();
        pass.bind(TEXTURE_BINDINGS.clear()
                .texture2D(ChaosGpuLayout.UNIT_MAIN, executor.minecraftTexture(texture))
                .texture2D(ChaosGpuLayout.UNIT_OVERLAY, executor.minecraftTexture(emissiveTexture != null ? emissiveTexture : texture))
                .texture2D(ChaosGpuLayout.UNIT_LIGHTMAP, executor.lightmapTexture()));
    }

    public void setColor(ChaosGpuRenderPass pass, float red, float green, float blue, float alpha) {
        pass.uniformFloat4(this.colorModulator, red, green, blue, alpha);
    }

    public void setModelView(ChaosGpuRenderPass pass, Matrix4fc modelViewMatrix) {
        pass.uniformMatrix4(this.modelView, modelViewMatrix);
    }

    public void setLight(ChaosGpuRenderPass pass, int packedLight, boolean boneLights) {
        pass.uniformInt2(this.lightUv, packedLight & 0xFFFF, packedLight >>> 16 & 0xFFFF);
        pass.uniformInt(this.useBoneLightSampler, boneLights ? 1 : 0);
        pass.uniformInt(this.useWorldLightVolume, 0);
    }

    public void setSkeleton(ChaosGpuRenderPass pass, int bones, boolean resolved, int poseBase) {
        pass.uniformInt(this.boneCount, bones);
        pass.uniformInt(this.boneDataResolved, resolved ? 1 : 0);
        pass.uniformInt(this.bonePoseBase, poseBase);
    }

    public void setEmissive(ChaosGpuRenderPass pass, boolean enabled, float strength) {
        pass.uniformInt(this.useEmissiveLayer, enabled ? 1 : 0);
        pass.uniformFloat(this.emissiveStrength, strength);
    }

    public void setInstanceBase(ChaosGpuRenderPass pass, int base) {
        pass.uniformInt(this.instanceBase, base);
    }
}
