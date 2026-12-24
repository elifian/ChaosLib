//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSamplerDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSamplerObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

final class ChaosGlSampler extends ChaosGlResource implements ChaosGpuSamplerObject {
    private final ChaosGpuSamplerDescriptor descriptor;

    private ChaosGlSampler(ChaosGlExecutor owner, int id, ChaosGpuSamplerDescriptor descriptor) {
        super(owner, "sampler", id, true);
        this.descriptor = descriptor;
    }

    static ChaosGlSampler create(ChaosGlExecutor owner, ChaosGpuSamplerDescriptor descriptor) {
        int id = GL33.glGenSamplers();
        GL33.glSamplerParameteri(id, GL11.GL_TEXTURE_MIN_FILTER, minFilter(descriptor));
        GL33.glSamplerParameteri(id, GL11.GL_TEXTURE_MAG_FILTER, descriptor.magFilter() == ChaosGpuSamplerDescriptor.Filter.LINEAR ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        GL33.glSamplerParameteri(id, GL11.GL_TEXTURE_WRAP_S, wrap(descriptor.wrapU()));
        GL33.glSamplerParameteri(id, GL11.GL_TEXTURE_WRAP_T, wrap(descriptor.wrapV()));
        GL33.glSamplerParameteri(id, GL12.GL_TEXTURE_WRAP_R, wrap(descriptor.wrapW()));
        if (descriptor.compare() == null) {
            GL33.glSamplerParameteri(id, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE);
        } else {
            GL33.glSamplerParameteri(id, GL14.GL_TEXTURE_COMPARE_MODE, GL30.GL_COMPARE_REF_TO_TEXTURE);
            GL33.glSamplerParameteri(id, GL14.GL_TEXTURE_COMPARE_FUNC, ChaosGlPass.glCompare(descriptor.compare()));
        }
        return new ChaosGlSampler(owner, id, descriptor);
    }

    private static int minFilter(ChaosGpuSamplerDescriptor descriptor) {
        boolean linear = descriptor.minFilter() == ChaosGpuSamplerDescriptor.Filter.LINEAR;
        return switch (descriptor.mipmapMode()) {
            case NONE -> linear ? GL11.GL_LINEAR : GL11.GL_NEAREST;
            case NEAREST -> linear ? GL11.GL_LINEAR_MIPMAP_NEAREST : GL11.GL_NEAREST_MIPMAP_NEAREST;
            case LINEAR -> linear ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_NEAREST_MIPMAP_LINEAR;
        };
    }

    private static int wrap(ChaosGpuSamplerDescriptor.Wrap wrap) {
        return switch (wrap) {
            case CLAMP_TO_EDGE -> GL12.GL_CLAMP_TO_EDGE;
            case REPEAT -> GL11.GL_REPEAT;
            case MIRRORED_REPEAT -> GL14.GL_MIRRORED_REPEAT;
        };
    }

    @Override
    public ChaosGpuSamplerDescriptor descriptor() {
        return this.descriptor;
    }

    @Override
    ChaosGlDeletionQueue.Kind kind() {
        return ChaosGlDeletionQueue.Kind.SAMPLER;
    }
}
