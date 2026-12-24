//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuCompare;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSamplerDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSamplerObject;
import java.nio.LongBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkSamplerCreateInfo;

/**
 * VkSampler handles for one descriptor. A shader declares whether it compares, and host depth is stored reversed, so
 * the handle is picked per binding from up to four variants created on first use.
 */
final class ChaosVkSampler extends ChaosVkResource implements ChaosGpuSamplerObject {
    private static final int REVERSED = 1;
    private static final int COMPARES = 2;

    private final ChaosGpuSamplerDescriptor descriptor;
    private final long[] handles = new long[4];

    ChaosVkSampler(ChaosVkExecutor owner, ChaosGpuSamplerDescriptor descriptor) {
        super(owner, "sampler");
        this.descriptor = descriptor;
        this.tracked = false;
    }

    @Override
    public ChaosGpuSamplerDescriptor descriptor() {
        return this.descriptor;
    }

    /** The handle for a texture whose depth is reversed or not, bound where the shader does or does not compare. */
    long handle(boolean reversedDepth, boolean compares) {
        int variant = (reversedDepth ? REVERSED : 0) | (compares ? COMPARES : 0);
        long cached = this.handles[variant];
        if (cached != 0L) return cached;
        long created = create(reversedDepth, compares);
        this.handles[variant] = created;
        return created;
    }

    private long create(boolean reversedDepth, boolean compares) {
        ChaosVkDevice device = this.owner.device;
        ChaosGpuCompare compare = this.descriptor.compare() == null ? ChaosGpuCompare.LESS_EQUAL : this.descriptor.compare();
        if (reversedDepth) compare = ChaosGpuSamplerDescriptor.mirrored(compare);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSamplerCreateInfo samplerInfo = VkSamplerCreateInfo.calloc(stack)
                    .sType$Default()
                    .magFilter(filter(this.descriptor.magFilter()))
                    .minFilter(filter(this.descriptor.minFilter()))
                    .mipmapMode(this.descriptor.mipmapMode() == ChaosGpuSamplerDescriptor.MipmapMode.LINEAR ? VK10.VK_SAMPLER_MIPMAP_MODE_LINEAR : VK10.VK_SAMPLER_MIPMAP_MODE_NEAREST)
                    .addressModeU(wrap(this.descriptor.wrapU()))
                    .addressModeV(wrap(this.descriptor.wrapV()))
                    .addressModeW(wrap(this.descriptor.wrapW()))
                    .compareEnable(compares)
                    .compareOp(compare.ordinal())
                    .minLod(0.0f)
                    .maxLod(this.descriptor.mipmapMode() == ChaosGpuSamplerDescriptor.MipmapMode.NONE ? 0.0f : VK10.VK_LOD_CLAMP_NONE)
                    .borderColor(VK10.VK_BORDER_COLOR_FLOAT_TRANSPARENT_BLACK);
            LongBuffer handle = stack.mallocLong(1);
            device.check(VK10.vkCreateSampler(device.vk, samplerInfo, null, handle), "create a sampler");
            device.label(VK10.VK_OBJECT_TYPE_SAMPLER, handle.get(0), "ChaosGpu sampler object " + this.descriptor);
            return handle.get(0);
        }
    }

    private static int filter(ChaosGpuSamplerDescriptor.Filter filter) {
        return filter == ChaosGpuSamplerDescriptor.Filter.LINEAR ? VK10.VK_FILTER_LINEAR : VK10.VK_FILTER_NEAREST;
    }

    private static int wrap(ChaosGpuSamplerDescriptor.Wrap wrap) {
        return switch (wrap) {
            case CLAMP_TO_EDGE -> VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
            case REPEAT -> VK10.VK_SAMPLER_ADDRESS_MODE_REPEAT;
            case MIRRORED_REPEAT -> VK10.VK_SAMPLER_ADDRESS_MODE_MIRRORED_REPEAT;
        };
    }

    @Override
    void onClose() {
        ChaosVkDevice device = this.owner.device;
        long[] created = this.handles.clone();
        device.destroyLater(() -> {
            for (long handle : created) {
                if (handle != 0L) VK10.vkDestroySampler(device.vk, handle, null);
            }
        });
    }
}
