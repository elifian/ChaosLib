package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkGlslTranslator.Descriptor;
import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkGlslTranslator.DescriptorKind;
import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkGlslTranslator.Member;
import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkGlslTranslator.Translation;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.List;
import org.lwjgl.opengl.GL20;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.KHRPushDescriptor;
import org.lwjgl.vulkan.VkComputePipelineCreateInfo;
import org.lwjgl.vulkan.VkDescriptorSetLayoutBinding;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkPipelineLayoutCreateInfo;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;

import static org.lwjgl.vulkan.VK10.*;

final class ChaosVkComputeProgram {
    final String label;
    final Descriptor[] descriptors;
    final int uniformBytes;
    final long pipeline;
    final long pipelineLayout;
    private final long setLayout;
    private final ByteBuffer uniforms;
    private final Int2IntOpenHashMap uniformOffsets = new Int2IntOpenHashMap();
    private final Int2IntOpenHashMap samplerDescriptors = new Int2IntOpenHashMap();
    private final int[] samplerUnits;

    private ChaosVkComputeProgram(String label, Descriptor[] descriptors, int uniformBytes, long setLayout,
                                  long pipelineLayout, long pipeline) {
        this.label = label;
        this.descriptors = descriptors;
        this.uniformBytes = uniformBytes;
        this.setLayout = setLayout;
        this.pipelineLayout = pipelineLayout;
        this.pipeline = pipeline;
        this.uniforms = MemoryUtil.memCalloc(Math.max(uniformBytes, 16));
        this.samplerUnits = new int[descriptors.length];
        this.uniformOffsets.defaultReturnValue(-1);
        this.samplerDescriptors.defaultReturnValue(-1);
    }

    static ChaosVkComputeProgram create(ChaosVkDevice device, ChaosVkShaderCompiler compiler, int glProgram,
                                        String label, String source)
            throws ChaosVkException, ChaosVkGlslTranslator.UnsupportedShaderException {
        Translation translation = ChaosVkGlslTranslator.translate(compiler.preprocess(source, label));
        List<Descriptor> descriptors = translation.descriptors();
        int descriptorCount = descriptors.size() + (translation.members().isEmpty() ? 0 : 1);
        if (descriptorCount > device.maxPushDescriptors) {
            throw new ChaosVkGlslTranslator.UnsupportedShaderException(descriptorCount + " descriptors");
        }
        ByteBuffer spirv = compiler.compileCompute(translation.source(), label);
        long module = 0L;
        long setLayout = 0L;
        long pipelineLayout = 0L;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long[] handle = new long[1];
            VkShaderModuleCreateInfo moduleInfo = VkShaderModuleCreateInfo.calloc(stack).sType$Default().pCode(spirv);
            ChaosVkDevice.check(vkCreateShaderModule(device.device, moduleInfo, null, handle), "vkCreateShaderModule");
            module = handle[0];

            VkDescriptorSetLayoutBinding.Buffer bindings = VkDescriptorSetLayoutBinding.calloc(descriptorCount, stack);
            for (Descriptor descriptor : descriptors) {
                bindings.get().binding(descriptor.binding()).descriptorType(vulkanType(descriptor.kind()))
                        .descriptorCount(1).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT);
            }
            if (!translation.members().isEmpty()) {
                bindings.get().binding(ChaosVkGlslTranslator.LOOSE_UNIFORM_BINDING)
                        .descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER)
                        .descriptorCount(1).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT);
            }
            bindings.flip();
            VkDescriptorSetLayoutCreateInfo setInfo = VkDescriptorSetLayoutCreateInfo.calloc(stack)
                    .sType$Default()
                    .flags(KHRPushDescriptor.VK_DESCRIPTOR_SET_LAYOUT_CREATE_PUSH_DESCRIPTOR_BIT_KHR)
                    .pBindings(bindings);
            ChaosVkDevice.check(vkCreateDescriptorSetLayout(device.device, setInfo, null, handle),
                    "vkCreateDescriptorSetLayout");
            setLayout = handle[0];

            VkPipelineLayoutCreateInfo layoutInfo = VkPipelineLayoutCreateInfo.calloc(stack)
                    .sType$Default()
                    .pSetLayouts(stack.longs(setLayout));
            ChaosVkDevice.check(vkCreatePipelineLayout(device.device, layoutInfo, null, handle),
                    "vkCreatePipelineLayout");
            pipelineLayout = handle[0];

            VkComputePipelineCreateInfo.Buffer pipelineInfo = VkComputePipelineCreateInfo.calloc(1, stack)
                    .sType$Default()
                    .layout(pipelineLayout);
            pipelineInfo.stage().sType$Default().stage(VK_SHADER_STAGE_COMPUTE_BIT).module(module)
                    .pName(stack.UTF8("main"));
            ChaosVkDevice.check(vkCreateComputePipelines(device.device, VK_NULL_HANDLE, pipelineInfo, null, handle),
                    "vkCreateComputePipelines");
            ChaosVkComputeProgram program = new ChaosVkComputeProgram(label, descriptors.toArray(Descriptor[]::new),
                    translation.uniformBytes(), setLayout, pipelineLayout, handle[0]);
            program.mapLocations(glProgram, translation.members());
            setLayout = 0L;
            pipelineLayout = 0L;
            return program;
        } finally {
            if (module != 0L) {
                vkDestroyShaderModule(device.device, module, null);
            }
            if (pipelineLayout != 0L) {
                vkDestroyPipelineLayout(device.device, pipelineLayout, null);
            }
            if (setLayout != 0L) {
                vkDestroyDescriptorSetLayout(device.device, setLayout, null);
            }
            MemoryUtil.memFree(spirv);
        }
    }

    private void mapLocations(int glProgram, List<Member> members) {
        for (Member member : members) {
            if (member.arrayLength() == 0) {
                map(GL20.glGetUniformLocation(glProgram, member.name()), member.offset());
                continue;
            }
            for (int element = 0; element < member.arrayLength(); element++) {
                map(GL20.glGetUniformLocation(glProgram, member.name() + "[" + element + "]"),
                        member.offset() + element * member.stride());
            }
        }
        for (int index = 0; index < this.descriptors.length; index++) {
            DescriptorKind kind = this.descriptors[index].kind();
            if (kind == DescriptorKind.SAMPLED_TEXTURE || kind == DescriptorKind.TEXEL_BUFFER) {
                int location = GL20.glGetUniformLocation(glProgram, this.descriptors[index].name());
                if (location >= 0) {
                    this.samplerDescriptors.put(location, index);
                }
            }
        }
    }

    private void map(int location, int offset) {
        if (location >= 0) {
            this.uniformOffsets.put(location, offset);
        }
    }

    private static int vulkanType(DescriptorKind kind) {
        return switch (kind) {
            case STORAGE_BUFFER -> VK_DESCRIPTOR_TYPE_STORAGE_BUFFER;
            case UNIFORM_BUFFER -> VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER;
            case SAMPLED_TEXTURE -> VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER;
            case TEXEL_BUFFER -> VK_DESCRIPTOR_TYPE_UNIFORM_TEXEL_BUFFER;
            case STORAGE_IMAGE -> VK_DESCRIPTOR_TYPE_STORAGE_IMAGE;
        };
    }

    int samplerUnit(int descriptor) {
        return this.samplerUnits[descriptor];
    }

    ByteBuffer uniforms() {
        return this.uniforms;
    }

    void setInts(int location, int x, int y, int z, int components) {
        int sampler = this.samplerDescriptors.get(location);
        if (sampler >= 0) {
            this.samplerUnits[sampler] = x;
            return;
        }
        int offset = this.uniformOffsets.get(location);
        if (offset < 0) {
            return;
        }
        this.uniforms.putInt(offset, x);
        if (components > 1) {
            this.uniforms.putInt(offset + 4, y);
        }
        if (components > 2) {
            this.uniforms.putInt(offset + 8, z);
        }
    }

    void setFloats(int location, float x, float y, float z, float w, int components) {
        int offset = this.uniformOffsets.get(location);
        if (offset < 0) {
            return;
        }
        this.uniforms.putFloat(offset, x);
        if (components > 1) {
            this.uniforms.putFloat(offset + 4, y);
        }
        if (components > 2) {
            this.uniforms.putFloat(offset + 8, z);
        }
        if (components > 3) {
            this.uniforms.putFloat(offset + 12, w);
        }
    }

    void setVec4s(int location, FloatBuffer values) {
        int offset = this.uniformOffsets.get(location);
        if (offset < 0) {
            return;
        }
        int floats = Math.min(values.remaining(), (this.uniformBytes - offset) / Float.BYTES);
        for (int index = 0; index < floats; index++) {
            this.uniforms.putFloat(offset + index * Float.BYTES, values.get(values.position() + index));
        }
    }

    void destroy(ChaosVkDevice device) {
        vkDestroyPipeline(device.device, this.pipeline, null);
        vkDestroyPipelineLayout(device.device, this.pipelineLayout, null);
        vkDestroyDescriptorSetLayout(device.device, this.setLayout, null);
        MemoryUtil.memFree(this.uniforms);
    }
}
