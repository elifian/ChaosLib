package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkGlslTranslator.Descriptor;
import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRPushDescriptor;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

import static org.lwjgl.vulkan.VK10.*;

final class ChaosVkComputePass implements ChaosGpuComputePass {
    private static final int SLOTS = 64;

    private final ChaosVkExecutor executor;
    private final ChaosGpuBuffer[] storage = new ChaosGpuBuffer[SLOTS];
    private final ChaosGpuBuffer[] uniformBuffers = new ChaosGpuBuffer[SLOTS];
    private final ChaosGpuResource[] textures = new ChaosGpuResource[SLOTS];
    private final ChaosGpuTexture[] images = new ChaosGpuTexture[SLOTS];
    private final int[] imageLevels = new int[SLOTS];
    private final ChaosGpuTextureFormat[] imageFormats = new ChaosGpuTextureFormat[SLOTS];
    private final Map<String, ChaosGpuBuffer> namedUniformBlocks = new HashMap<>();
    private ChaosGpuComputePass gl;
    private ChaosGpuPipeline pipeline;
    private ChaosVkComputeProgram program;
    private boolean async;
    private boolean recorded;

    ChaosVkComputePass(ChaosVkExecutor executor) {
        this.executor = executor;
    }

    ChaosVkComputePass begin(ChaosGpuComputePass glPass) {
        this.gl = glPass;
        this.pipeline = null;
        this.program = null;
        this.async = false;
        this.recorded = false;
        Arrays.fill(this.storage, null);
        Arrays.fill(this.uniformBuffers, null);
        Arrays.fill(this.textures, null);
        Arrays.fill(this.images, null);
        this.namedUniformBlocks.clear();
        return this;
    }

    @Override
    public void setPipeline(ChaosGpuPipeline pipeline) {
        this.gl.setPipeline(pipeline);
        this.pipeline = pipeline;
        this.program = this.async ? this.executor.program(pipeline) : null;
    }

    @Override
    public void restorePipeline() {
        this.gl.restorePipeline();
    }

    @Override
    public void bind(ChaosGpuBindings bindings) {
        this.executor.mirroring = true;
        try {
            this.gl.bind(bindings);
        } finally {
            this.executor.mirroring = false;
        }
        for (int index = 0; index < bindings.size(); index++) {
            int slot = bindings.slot(index);
            if (slot < 0 || slot >= SLOTS) {
                continue;
            }
            ChaosGpuResource resource = bindings.resource(index);
            switch (bindings.kind(index)) {
                case STORAGE -> this.storage[slot] = (ChaosGpuBuffer) resource;
                case UNIFORM -> this.uniformBuffers[slot] = (ChaosGpuBuffer) resource;
                case TEXTURE_BUFFER, TEXTURE_1D, TEXTURE_2D, TEXTURE_3D -> this.textures[slot] = resource;
                case IMAGE -> {
                    this.images[slot] = (ChaosGpuTexture) resource;
                    this.imageLevels[slot] = bindings.level(index);
                    this.imageFormats[slot] = bindings.format(index);
                }
                case FEEDBACK -> {
                }
            }
        }
    }

    @Override
    public void uniformInt(int slot, int value) {
        this.gl.uniformInt(slot, value);
        if (this.program != null) {
            this.program.setInts(slot, value, 0, 0, 1);
        }
    }

    @Override
    public void uniformInt2(int slot, int x, int y) {
        this.gl.uniformInt2(slot, x, y);
        if (this.program != null) {
            this.program.setInts(slot, x, y, 0, 2);
        }
    }

    @Override
    public void uniformInt3(int slot, int x, int y, int z) {
        this.gl.uniformInt3(slot, x, y, z);
        if (this.program != null) {
            this.program.setInts(slot, x, y, z, 3);
        }
    }

    @Override
    public void uniformFloat(int slot, float value) {
        this.gl.uniformFloat(slot, value);
        if (this.program != null) {
            this.program.setFloats(slot, value, 0.0f, 0.0f, 0.0f, 1);
        }
    }

    @Override
    public void uniformFloat2(int slot, float x, float y) {
        this.gl.uniformFloat2(slot, x, y);
        if (this.program != null) {
            this.program.setFloats(slot, x, y, 0.0f, 0.0f, 2);
        }
    }

    @Override
    public void uniformFloat3(int slot, float x, float y, float z) {
        this.gl.uniformFloat3(slot, x, y, z);
        if (this.program != null) {
            this.program.setFloats(slot, x, y, z, 0.0f, 3);
        }
    }

    @Override
    public void uniformFloat4(int slot, float x, float y, float z, float w) {
        this.gl.uniformFloat4(slot, x, y, z, w);
        if (this.program != null) {
            this.program.setFloats(slot, x, y, z, w, 4);
        }
    }

    @Override
    public void uniformFloat4Array(int slot, FloatBuffer values) {
        this.gl.uniformFloat4Array(slot, values);
        if (this.program != null) {
            this.program.setVec4s(slot, values);
        }
    }

    @Override
    public void uniformMatrix4(int slot, Matrix4fc matrix) {
        this.gl.uniformMatrix4(slot, matrix);
        if (this.program != null) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                this.program.setVec4s(slot, matrix.get(stack.mallocFloat(16)));
            }
        }
    }

    @Override
    public void uniformMatrix4(int slot, FloatBuffer matrix) {
        this.gl.uniformMatrix4(slot, matrix);
        if (this.program != null) {
            this.program.setVec4s(slot, matrix);
        }
    }

    @Override
    public void uniformBlock(String name, int binding, ChaosGpuBuffer buffer) {
        this.executor.mirroring = true;
        try {
            this.gl.uniformBlock(name, binding, buffer);
        } finally {
            this.executor.mirroring = false;
        }
        if (binding >= 0 && binding < SLOTS) {
            this.uniformBuffers[binding] = buffer;
        }
        this.namedUniformBlocks.put(name, buffer);
    }

    @Override
    public void barrier(int barriers) {
        if (this.recorded) {
            this.executor.queue.barrier();
        } else {
            this.gl.barrier(barriers);
        }
    }

    @Override
    public void dispatch(int groupsX, int groupsY, int groupsZ) {
        if (!this.async || this.program == null
                || !recordDispatch(this.program, groupsX, groupsY, groupsZ, null, 0L)) {
            claimBound();
            this.gl.dispatch(groupsX, groupsY, groupsZ);
        }
    }

    @Override
    public void dispatchIndirect(ChaosGpuBuffer buffer, long byteOffset) {
        if (!this.async || this.program == null || !recordDispatch(this.program, 0, 0, 0, buffer, byteOffset)) {
            claimBound();
            this.gl.dispatchIndirect(buffer, byteOffset);
        }
    }

    private void claimBound() {
        for (int slot = 0; slot < SLOTS; slot++) {
            claim(this.storage[slot]);
            claim(this.uniformBuffers[slot]);
            if (this.textures[slot] instanceof ChaosGpuTexture texture) {
                claim(ChaosGlInterop.textureBufferSource(texture));
                claim(texture);
            }
            claim(this.images[slot]);
        }
        this.namedUniformBlocks.values().forEach(this::claim);
    }

    private void claim(ChaosGpuBuffer buffer) {
        ChaosVkSharedBuffer shared = buffer == null ? null : this.executor.sharedStorage(buffer);
        if (shared != null) {
            this.executor.queue.release(shared);
        }
    }

    private void claim(ChaosGpuTexture texture) {
        ChaosVkSharedImage shared = texture == null ? null : this.executor.sharedImage(texture);
        if (shared != null) {
            this.executor.queue.release(shared);
        }
    }

    private boolean recordDispatch(ChaosVkComputeProgram program, int groupsX, int groupsY, int groupsZ,
                                   ChaosGpuBuffer indirect, long indirectOffset) {
        ChaosVkSharedBuffer indirectStorage = null;
        if (indirect != null && (indirectStorage = this.executor.share(indirect)) == null) {
            return false;
        }
        ChaosVkQueue queue = this.executor.queue;
        boolean joined = !this.recorded && queue.isRecording();
        VkCommandBuffer commands = queue.commands();
        long uniformOffset = 0L;
        if (program.uniformBytes > 0) {
            uniformOffset = queue.pushUniforms(program.uniforms(), program.uniformBytes);
            if (uniformOffset < 0L) {
                queue.submit();
                commands = queue.commands();
                uniformOffset = queue.pushUniforms(program.uniforms(), program.uniformBytes);
                if (uniformOffset < 0L) {
                    return false;
                }
            }
        }
        Descriptor[] descriptors = program.descriptors;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            int count = descriptors.length + (program.uniformBytes > 0 ? 1 : 0);
            VkWriteDescriptorSet.Buffer writes = VkWriteDescriptorSet.calloc(count, stack);
            for (int index = 0; index < descriptors.length; index++) {
                VkWriteDescriptorSet write = writes.get(index).sType$Default().dstBinding(descriptors[index].binding());
                if (!describe(descriptors[index], index, program, write, stack)) {
                    return false;
                }
            }
            if (program.uniformBytes > 0) {
                writes.get(descriptors.length).sType$Default()
                        .dstBinding(ChaosVkGlslTranslator.LOOSE_UNIFORM_BINDING)
                        .descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER)
                        .descriptorCount(1)
                        .pBufferInfo(VkDescriptorBufferInfo.calloc(1, stack)
                                .buffer(queue.uniformBuffer()).offset(uniformOffset).range(program.uniformBytes));
            }
            if (indirectStorage != null) {
                queue.acquire(indirectStorage);
            }
            if (joined) {
                queue.barrier();
            }
            this.recorded = true;
            vkCmdBindPipeline(commands, VK_PIPELINE_BIND_POINT_COMPUTE, program.pipeline);
            KHRPushDescriptor.vkCmdPushDescriptorSetKHR(commands, VK_PIPELINE_BIND_POINT_COMPUTE,
                    program.pipelineLayout, 0, writes);
            if (indirectStorage != null) {
                vkCmdDispatchIndirect(commands, indirectStorage.buffer, indirectOffset);
            } else {
                vkCmdDispatch(commands, groupsX, groupsY, groupsZ);
            }
        }
        return true;
    }

    private boolean describe(Descriptor descriptor, int index, ChaosVkComputeProgram program,
                             VkWriteDescriptorSet write, MemoryStack stack) {
        ChaosVkResources resources = this.executor.resources;
        switch (descriptor.kind()) {
            case STORAGE_BUFFER -> {
                ChaosGpuBuffer buffer = this.storage[descriptor.slot()];
                if (buffer == null) {
                    write.descriptorType(VK_DESCRIPTOR_TYPE_STORAGE_BUFFER).descriptorCount(1).pBufferInfo(
                            VkDescriptorBufferInfo.calloc(1, stack).buffer(resources.emptyStorage)
                                    .range(ChaosVkResources.EMPTY_STORAGE_BYTES));
                    return true;
                }
                ChaosVkSharedBuffer shared = acquire(buffer);
                if (shared == null) {
                    return false;
                }
                write.descriptorType(VK_DESCRIPTOR_TYPE_STORAGE_BUFFER).descriptorCount(1).pBufferInfo(
                        VkDescriptorBufferInfo.calloc(1, stack).buffer(shared.buffer).range(VK_WHOLE_SIZE));
                return true;
            }
            case UNIFORM_BUFFER -> {
                ChaosGpuBuffer buffer = descriptor.slot() >= 0 ? this.uniformBuffers[descriptor.slot()]
                        : this.namedUniformBlocks.get(descriptor.name());
                ChaosVkSharedBuffer shared = buffer == null ? null : acquire(buffer);
                if (shared == null) {
                    return false;
                }
                write.descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1).pBufferInfo(
                        VkDescriptorBufferInfo.calloc(1, stack).buffer(shared.buffer).range(VK_WHOLE_SIZE));
                return true;
            }
            case SAMPLED_TEXTURE -> {
                int unit = program.samplerUnit(index);
                ChaosGpuResource bound = unit >= 0 && unit < SLOTS ? this.textures[unit] : null;
                if (bound == null) {
                    write.descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).pImageInfo(
                            VkDescriptorImageInfo.calloc(1, stack).sampler(resources.sampler)
                                    .imageView(resources.emptyImageView())
                                    .imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL));
                    return true;
                }
                ChaosVkSharedImage image = bound instanceof ChaosGpuTexture texture
                        ? this.executor.sampledImage(texture) : null;
                if (image == null) {
                    return false;
                }
                long sampler;
                try {
                    sampler = resources.sampler(ChaosGlInterop.textureSampler((ChaosGpuTexture) bound));
                } catch (ChaosVkException failure) {
                    return false;
                }
                this.executor.queue.acquire(image);
                write.descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).pImageInfo(
                        VkDescriptorImageInfo.calloc(1, stack).sampler(sampler).imageView(image.sampledView)
                                .imageLayout(VK_IMAGE_LAYOUT_GENERAL));
                return true;
            }
            case STORAGE_IMAGE -> {
                int slot = descriptor.slot();
                ChaosGpuTexture texture = slot >= 0 && slot < SLOTS ? this.images[slot] : null;
                ChaosVkSharedImage image = texture == null ? null : this.executor.shareTexture(texture);
                if (image == null || image.format != this.imageFormats[slot]) {
                    return false;
                }
                long view;
                try {
                    view = image.storageView(this.executor.device, this.imageLevels[slot]);
                } catch (ChaosVkException failure) {
                    return false;
                }
                if (view == 0L) {
                    return false;
                }
                this.executor.queue.acquire(image);
                write.descriptorType(VK_DESCRIPTOR_TYPE_STORAGE_IMAGE).descriptorCount(1).pImageInfo(
                        VkDescriptorImageInfo.calloc(1, stack).imageView(view).imageLayout(VK_IMAGE_LAYOUT_GENERAL));
                return true;
            }
            case TEXEL_BUFFER -> {
                int unit = program.samplerUnit(index);
                if (unit < 0 || unit >= SLOTS || !(this.textures[unit] instanceof ChaosGpuTexture texture)) {
                    return false;
                }
                ChaosGpuBuffer source = ChaosGlInterop.textureBufferSource(texture);
                ChaosGpuTextureBufferFormat format = ChaosGlInterop.textureBufferFormat(texture);
                ChaosVkSharedBuffer shared = source == null || format == null ? null : acquire(source);
                long view = shared == null ? 0L : resources.texelView(shared, format);
                if (view == 0L) {
                    return false;
                }
                write.descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_TEXEL_BUFFER).descriptorCount(1)
                        .pTexelBufferView(stack.longs(view));
                return true;
            }
        }
        return false;
    }

    private ChaosVkSharedBuffer acquire(ChaosGpuBuffer buffer) {
        ChaosVkSharedBuffer shared = this.executor.share(buffer);
        if (shared != null) {
            this.executor.queue.acquire(shared);
        }
        return shared;
    }

    @Override
    public void async() {
        this.async = true;
        if (this.pipeline != null && this.program == null) {
            this.program = this.executor.program(this.pipeline);
        }
    }

    @Override
    public void close() {
        this.gl.close();
        this.pipeline = null;
        this.program = null;
    }
}
