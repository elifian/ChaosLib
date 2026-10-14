package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSampler;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.mixin.engine.client.EffectInstanceProgramAccessor;
import dev.elifian.chaoslib.common.mixin.engine.client.ShaderInstanceProgramAccessor;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL40;
import org.lwjgl.opengl.GL43;

@ClientOnly
public final class ChaosGlInterop {
    private static final int NO_PROGRAM = -1;
    private static boolean drawsPatches;

    private ChaosGlInterop() {
    }

    public static int drawMode(int mode) {
        return drawsPatches && mode == GL11.GL_TRIANGLES ? GL40.GL_PATCHES : mode;
    }

    public static void forgetBoundPipeline() {
        drawsPatches = false;
    }

    static void setDrawsPatches(boolean patches) {
        if (patches && !drawsPatches) {
            GL40.glPatchParameteri(GL40.GL_PATCH_VERTICES, 3);
        }
        drawsPatches = patches;
    }

    static void useProgram(int program) {
        GL20.glUseProgram(program);
        ShaderInstanceProgramAccessor.chaoslib$setLastProgramId(NO_PROGRAM);
        EffectInstanceProgramAccessor.chaoslib$setLastProgramId(NO_PROGRAM);
    }

    public static int id(ChaosGpuResource resource) {
        if (!(resource instanceof ChaosGlResource glResource)) {
            return 0;
        }
        if (glResource instanceof ChaosGlRenderTarget target) {
            glResource.owner.touch(target);
        } else {
            glResource.owner.touch(glResource);
        }
        return glResource.id;
    }

    public static ChaosGpuTextureFormat ownedTexture2DFormat(ChaosGpuTexture texture) {
        return texture instanceof ChaosGlTexture glTexture && glTexture.owned && !glTexture.isClosed()
                && glTexture.target == GL11.GL_TEXTURE_2D && glTexture.source == null ? glTexture.format : null;
    }

    public static String computeSource(ChaosGpuPipeline pipeline) {
        return pipeline instanceof ChaosGlPipeline glPipeline ? glPipeline.computeSource : null;
    }

    public static int textureLevels(ChaosGpuTexture texture) {
        return texture instanceof ChaosGlTexture glTexture ? glTexture.levels : 1;
    }

    public static ChaosGpuSampler textureSampler(ChaosGpuTexture texture) {
        ChaosGpuSampler sampler = texture instanceof ChaosGlTexture glTexture ? glTexture.appliedSampler : null;
        return sampler != null ? sampler : ChaosGpuSampler.NEAREST_CLAMP.withMipmap(textureLevels(texture) > 1);
    }

    public static boolean isRenderTarget(ChaosGpuTexture texture) {
        return texture instanceof ChaosGlTexture glTexture && !glTexture.renderTargets.isEmpty();
    }

    public static void copyTexture(ChaosGpuTexture source, int target) {
        ChaosGlTexture from = (ChaosGlTexture) source;
        from.owner.touch(from);
        for (int level = 0; level < from.levels; level++) {
            GL43.glCopyImageSubData(from.id, from.target, level, 0, 0, 0, target, from.target, level, 0, 0, 0,
                    Math.max(1, from.width >> level), Math.max(1, from.height >> level), 1);
        }
    }

    public static int internalFormat(ChaosGpuTextureFormat format) {
        return ChaosGlTextureFormats.internal(format);
    }

    public static ChaosGpuBuffer textureBufferSource(ChaosGpuTexture texture) {
        return texture instanceof ChaosGlTexture view ? view.source : null;
    }

    public static ChaosGpuTextureBufferFormat textureBufferFormat(ChaosGpuTexture texture) {
        return texture instanceof ChaosGlTexture view ? view.bufferFormat : null;
    }

    public static ChaosGpuPipeline wrapProgram(int program, String label) {
        return new ChaosGlPipeline(executor(), label, program, null, false, null, false);
    }

    public static ChaosGpuTexture wrapTexture(int texture, String label) {
        return executor().foreignTexture(texture, label);
    }

    private static ChaosGlExecutor executor() {
        if (ChaosGpu.executor().unwrap() instanceof ChaosGlExecutor executor) {
            return executor;
        }
        throw new IllegalStateException("OpenGL interop requires the OpenGL executor");
    }
}
