//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.core.util.ChaosDigests;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPendingPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResourceBinding;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.KHRPushDescriptor;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkComputePipelineCreateInfo;
import org.lwjgl.vulkan.VkDescriptorSetLayoutBinding;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.lwjgl.vulkan.VkPipelineColorBlendAttachmentState;
import org.lwjgl.vulkan.VkPipelineColorBlendStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDynamicStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineInputAssemblyStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineLayoutCreateInfo;
import org.lwjgl.vulkan.VkPipelineMultisampleStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRasterizationStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRenderingCreateInfoKHR;
import org.lwjgl.vulkan.VkPipelineShaderStageCreateInfo;
import org.lwjgl.vulkan.VkPipelineTessellationStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineVertexInputDivisorStateCreateInfoEXT;
import org.lwjgl.vulkan.VkPipelineVertexInputStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineViewportStateCreateInfo;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;
import org.lwjgl.vulkan.VkSpecializationInfo;
import org.lwjgl.vulkan.VkSpecializationMapEntry;
import org.lwjgl.vulkan.VkVertexInputAttributeDescription;
import org.lwjgl.vulkan.VkVertexInputBindingDescription;
import org.lwjgl.vulkan.VkVertexInputBindingDivisorDescriptionEXT;

final class ChaosVkPipeline extends ChaosVkResource implements ChaosGpuPipeline {
    static final int KEY_TOPOLOGY = 0;
    static final int KEY_CULL = 1;
    static final int KEY_DEPTH_TEST = 2;
    static final int KEY_DEPTH_COMPARE = 3;
    static final int KEY_DEPTH_WRITE = 4;
    static final int KEY_DEPTH_BIAS = 5;
    static final int KEY_DISCARD = 6;
    static final int KEY_DEPTH_FORMAT = 7;
    static final int KEY_COLOR_COUNT = 8;
    static final int KEY_REVERSED_Z = 9;
    static final int KEY_HEADER = 10;

    private static final int ELEMENT_BITS = 8;
    private static final int ELEMENT_MASK = (1 << ELEMENT_BITS) - 1;
    private static final int PATCH_CONTROL_POINTS = 3;
    private static final Map<String, int[][]> KNOWN_VARIANTS = new ConcurrentHashMap<>();

    final boolean compute;
    final boolean tessellated;
    final ChaosGpuRenderState renderState;
    final Binding[] bindings;
    final ChaosVkSpirv.Interface[] vertexInputs;
    final long setLayout;
    final long layout;
    final ByteBuffer[] blocks;
    final List<ByteBuffer> blockList = new ArrayList<>(2);
    final long[] blockOffsets;
    long blockBuffer;
    final boolean pushed;
    boolean blocksDirty = true;
    long blockSubmit = -1L;
    long computePipeline;
    private final long[] modules;
    private final int[] stageBits;
    private final List<Uniform> uniforms = new ArrayList<>();
    private final Object2IntOpenHashMap<String> uniformIndices = new Object2IntOpenHashMap<>();
    private final Map<Variant, Variant> variants = new HashMap<>();
    private final Variant probe = new Variant();
    private final String identity;
    /** Caller specialization constants as id and value pairs; id 0 stays the reversed-Z flag of graphics pipelines. */
    private final int[] specialization;

    static final class Binding {
        final ChaosVkSpirv.ResourceKind kind;
        final String name;
        final int count;
        final int dim;
        final boolean arrayed;
        final ChaosVkSpirv.ScalarType scalar;
        final int block;
        final boolean writes;
        final boolean compares;
        final long stage;
        int slot;

        Binding(ChaosVkSpirv.Resource resource, int block, long stage) {
            this.kind = resource.kind();
            this.name = resource.name();
            this.count = resource.count();
            this.dim = resource.dim();
            this.arrayed = resource.arrayed();
            this.scalar = resource.scalar();
            this.block = block;
            this.writes = resource.writes();
            this.compares = resource.compares();
            this.stage = stage;
            this.slot = resource.autoBound() ? (resource.kind().isUnit() ? 0 : -1) : resource.binding();
        }

        boolean matches(ChaosGpuResourceBinding.Kind bindingKind) {
            return switch (bindingKind) {
                case TEXTURE -> this.kind == ChaosVkSpirv.ResourceKind.SAMPLED || this.kind == ChaosVkSpirv.ResourceKind.TEXEL_BUFFER;
                case IMAGE -> this.kind == ChaosVkSpirv.ResourceKind.STORAGE_IMAGE || this.kind == ChaosVkSpirv.ResourceKind.STORAGE_TEXEL_BUFFER;
                case UNIFORM_BLOCK -> this.kind == ChaosVkSpirv.ResourceKind.UNIFORM_BUFFER;
                case STORAGE_BLOCK -> this.kind == ChaosVkSpirv.ResourceKind.STORAGE_BUFFER;
            };
        }
    }

    private record Target(int block, int offset) {
    }

    private static final class Uniform {
        final String name;
        final List<Target> targets = new ArrayList<>(2);
        final List<Binding> samplers = new ArrayList<>(1);
        ChaosVkSpirv.ScalarType scalar = ChaosVkSpirv.ScalarType.FLOAT;
        int components;
        int columns;
        int count = 1;
        int arrayStride;
        int matrixStride;

        Uniform(String name) {
            this.name = name;
        }
    }

    static final class Variant {
        private int[] key = new int[0];
        private int length;
        private int hash;
        long handle;
        CompletableFuture<Long> warming;

        private void set(int[] source, int count) {
            if (this.key.length < count) this.key = new int[count];
            System.arraycopy(source, 0, this.key, 0, count);
            this.length = count;
            int hash = 1;
            for (int index = 0; index < count; index++) hash = 31 * hash + source[index];
            this.hash = hash;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Variant variant && Arrays.equals(this.key, 0, this.length, variant.key, 0, variant.length);
        }

        @Override
        public int hashCode() {
            return this.hash;
        }
    }

    private record Compiled(ChaosVkSpirv[] stages, String stagesIdentity, int[][] knownVariants) {
        static Compiled of(ChaosGpuPipelineDescriptor descriptor) {
            ChaosVkSpirv[] stages = compile(descriptor);
            if (descriptor.compute() != null) return new Compiled(stages, null, new int[0][]);
            String stagesIdentity = identity(stages);
            return new Compiled(stages, stagesIdentity, KNOWN_VARIANTS.getOrDefault(stagesIdentity, new int[0][]));
        }
    }

    private ChaosVkPipeline(ChaosVkExecutor owner, ChaosGpuPipelineDescriptor descriptor, Compiled compiled) {
        super(owner, descriptor.label());
        ChaosVkSpirv[] stages = compiled.stages();
        this.identity = compiled.stagesIdentity();
        this.compute = descriptor.compute() != null;
        this.tessellated = descriptor.tessellationEvaluation() != null;
        this.renderState = descriptor.renderState();
        this.blocks = new ByteBuffer[stages.length];
        this.blockOffsets = new long[stages.length];
        this.stageBits = new int[stages.length];
        this.specialization = specialization(descriptor);
        List<Binding> resolved = new ArrayList<>();
        ChaosVkSpirv.Interface[] inputs = new ChaosVkSpirv.Interface[0];
        for (int stage = 0; stage < stages.length; stage++) {
            ChaosVkSpirv spirv = stages[stage];
            this.stageBits[stage] = spirv.stage.vkBit;
            if (spirv.stage == ChaosVkSpirv.Stage.VERTEX) inputs = spirv.inputs.toArray(ChaosVkSpirv.Interface[]::new);
            for (ChaosVkSpirv.Resource resource : spirv.resources) {
                spirv.patch(resource.bindingWord(), resolved.size());
                spirv.patch(resource.setWord(), 0);
                boolean isBlock = resource.kind() == ChaosVkSpirv.ResourceKind.DEFAULT_BLOCK;
                Binding binding = new Binding(resource, isBlock ? stage : -1, spirv.stage.syncStage);
                if (resource.autoBound()) applyResourceBinding(binding, descriptor.resourceBindings());
                resolved.add(binding);
                if (isBlock) {
                    this.blocks[stage] = MemoryUtil.memCalloc(spirv.defaultBlockSize).order(ByteOrder.nativeOrder());
                    this.blockList.add(this.blocks[stage]);
                    addMembers(spirv, stage);
                } else if (resource.kind().isUnit()) {
                    uniformEntry(resource.name()).samplers.add(binding);
                }
            }
        }
        this.bindings = resolved.toArray(Binding[]::new);
        this.vertexInputs = inputs;
        ChaosVkDevice device = owner.device;
        this.modules = createShaderModules(device, stages);
        this.pushed = descriptorCount() <= device.maxPushDescriptors;
        this.setLayout = createSetLayout(device);
        this.layout = createPipelineLayout(device);
        if (this.compute) this.computePipeline = createComputePipeline(device);
        for (int[] key : compiled.knownVariants()) {
            Variant variant = new Variant();
            variant.set(key, key.length);
            variant.warming = CompletableFuture.supplyAsync(() -> createGraphics(variant.key));
            this.variants.put(variant, variant);
        }
    }

    private static int[] specialization(ChaosGpuPipelineDescriptor descriptor) {
        int[] pairs = new int[descriptor.specializationConstants().size() * 2];
        int cursor = 0;
        for (Int2IntMap.Entry constant : descriptor.specializationConstants().int2IntEntrySet()) {
            pairs[cursor++] = constant.getIntKey();
            pairs[cursor++] = constant.getIntValue();
        }
        return pairs;
    }

    /** Text without an explicit binding takes the binding the caller reflected for that name, like GL does after link. */
    private static void applyResourceBinding(Binding binding, List<ChaosGpuResourceBinding> resourceBindings) {
        for (ChaosGpuResourceBinding resourceBinding : resourceBindings) {
            if (resourceBinding.name().equals(binding.name) && binding.matches(resourceBinding.kind())) {
                binding.slot = resourceBinding.binding();
                return;
            }
        }
    }

    /** Specialization info for every stage, or null when there is nothing to specialize. */
    private VkSpecializationInfo specializationInfo(MemoryStack stack, boolean withReversedZ, int reversedZ) {
        int count = this.specialization.length / 2 + (withReversedZ ? 1 : 0);
        if (count == 0) return null;
        VkSpecializationMapEntry.Buffer entries = VkSpecializationMapEntry.calloc(count, stack);
        ByteBuffer values = stack.malloc(count * Integer.BYTES);
        int entry = 0;
        if (withReversedZ) {
            entries.get(entry).set(0, 0, Integer.BYTES);
            values.putInt(0, reversedZ);
            entry++;
        }
        for (int pair = 0; pair < this.specialization.length; pair += 2) {
            entries.get(entry).set(this.specialization[pair], entry * Integer.BYTES, Integer.BYTES);
            values.putInt(entry * Integer.BYTES, this.specialization[pair + 1]);
            entry++;
        }
        return VkSpecializationInfo.calloc(stack).pMapEntries(entries).pData(values);
    }

    private long[] createShaderModules(ChaosVkDevice device, ChaosVkSpirv[] stages) {
        long[] handles = new long[stages.length];
        try (MemoryStack stack = MemoryStack.stackPush()) {
            for (int stage = 0; stage < stages.length; stage++) {
                IntBuffer code = MemoryUtil.memAllocInt(stages[stage].words.length).put(stages[stage].words).flip();
                try {
                    VkShaderModuleCreateInfo moduleInfo = VkShaderModuleCreateInfo.calloc(stack).sType$Default().pCode(MemoryUtil.memByteBuffer(code));
                    LongBuffer moduleHandle = stack.mallocLong(1);
                    device.check(VK10.vkCreateShaderModule(device.vk, moduleInfo, null, moduleHandle), "create shader module for '" + this.label + "'");
                    handles[stage] = moduleHandle.get(0);
                    device.label(VK10.VK_OBJECT_TYPE_SHADER_MODULE, handles[stage], this.label);
                } finally {
                    MemoryUtil.memFree(code);
                }
            }
        }
        return handles;
    }

    private int descriptorCount() {
        int descriptors = 0;
        for (Binding binding : this.bindings) descriptors += binding.count;
        return descriptors;
    }

    private long createSetLayout(ChaosVkDevice device) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorSetLayoutBinding.Buffer layoutBindings = VkDescriptorSetLayoutBinding.calloc(this.bindings.length, stack);
            for (int index = 0; index < this.bindings.length; index++) {
                Binding binding = this.bindings[index];
                layoutBindings.get(index)
                        .binding(index)
                        .descriptorType(binding.kind.descriptorType)
                        .descriptorCount(binding.count)
                        .stageFlags(VK10.VK_SHADER_STAGE_ALL);
            }
            VkDescriptorSetLayoutCreateInfo setInfo = VkDescriptorSetLayoutCreateInfo.calloc(stack).sType$Default().flags(this.pushed ? KHRPushDescriptor.VK_DESCRIPTOR_SET_LAYOUT_CREATE_PUSH_DESCRIPTOR_BIT_KHR : 0).pBindings(layoutBindings);
            LongBuffer handle = stack.mallocLong(1);
            device.check(VK10.vkCreateDescriptorSetLayout(device.vk, setInfo, null, handle), "create descriptor set layout for '" + this.label + "'");
            device.label(VK10.VK_OBJECT_TYPE_DESCRIPTOR_SET_LAYOUT, handle.get(0), this.label);
            return handle.get(0);
        }
    }

    private long createPipelineLayout(ChaosVkDevice device) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPipelineLayoutCreateInfo layoutInfo = VkPipelineLayoutCreateInfo.calloc(stack).sType$Default().pSetLayouts(stack.longs(this.setLayout));
            LongBuffer handle = stack.mallocLong(1);
            device.check(VK10.vkCreatePipelineLayout(device.vk, layoutInfo, null, handle), "create pipeline layout for '" + this.label + "'");
            device.label(VK10.VK_OBJECT_TYPE_PIPELINE_LAYOUT, handle.get(0), this.label);
            return handle.get(0);
        }
    }

    private long createComputePipeline(ChaosVkDevice device) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkComputePipelineCreateInfo.Buffer pipelineInfo = VkComputePipelineCreateInfo.calloc(1, stack).sType$Default().layout(this.layout);
            pipelineInfo.stage()
                    .sType$Default()
                    .stage(VK10.VK_SHADER_STAGE_COMPUTE_BIT)
                    .module(this.modules[0])
                    .pName(stack.UTF8("main"))
                    .pSpecializationInfo(specializationInfo(stack, false, 0));
            LongBuffer handle = stack.mallocLong(1);
            device.check(VK10.vkCreateComputePipelines(device.vk, device.pipelineCache, pipelineInfo, null, handle), "create compute pipeline '" + this.label + "'");
            device.pipelineCacheDirty = true;
            device.label(VK10.VK_OBJECT_TYPE_PIPELINE, handle.get(0), this.label);
            return handle.get(0);
        }
    }

    static ChaosGpuPendingPipeline begin(ChaosVkExecutor owner, ChaosGpuPipelineDescriptor descriptor) {
        CompletableFuture<Compiled> compiled = CompletableFuture.supplyAsync(() -> Compiled.of(descriptor));
        return new ChaosGpuPendingPipeline() {
            private boolean finished;

            @Override
            public boolean isReady() {
                return compiled.isDone();
            }

            @Override
            public ChaosGpuPipeline finish() {
                if (this.finished) {
                    throw new IllegalStateException("Pipeline " + descriptor.label() + " is already finished");
                }
                this.finished = true;
                return new ChaosVkPipeline(owner, descriptor, compiled.join());
            }

            @Override
            public void cancel() {
                this.finished = true;
                compiled.cancel(false);
            }
        };
    }

    private static ChaosVkSpirv[] compile(ChaosGpuPipelineDescriptor descriptor) {
        String label = descriptor.label();
        if (descriptor.compute() != null) return new ChaosVkSpirv[] {stage(label, descriptor.compute(), ChaosVkSpirv.Stage.COMPUTE, false)};
        if (!descriptor.feedbackVaryings().isEmpty()) {
            throw new UnsupportedOperationException("Pipeline '" + label + "' needs transform feedback, which Vulkan does not provide");
        }
        boolean tessellated = descriptor.tessellationEvaluation() != null;
        boolean geometry = descriptor.geometry() != null;
        List<ChaosVkSpirv> stages = new ArrayList<>(5);
        stages.add(stage(label, descriptor.vertex(), ChaosVkSpirv.Stage.VERTEX, !tessellated && !geometry));
        addStage(stages, label, descriptor.tessellationControl(), ChaosVkSpirv.Stage.TESS_CONTROL, false);
        addStage(stages, label, descriptor.tessellationEvaluation(), ChaosVkSpirv.Stage.TESS_EVALUATION, !geometry);
        addStage(stages, label, descriptor.geometry(), ChaosVkSpirv.Stage.GEOMETRY, true);
        stages.add(stage(label, descriptor.fragment(), ChaosVkSpirv.Stage.FRAGMENT, false));
        relocate(stages.get(0).inputs, stages.get(0), descriptor.attributeLocations());
        ChaosVkSpirv fragment = stages.get(stages.size() - 1);
        relocate(fragment.outputs, fragment, descriptor.fragmentOutputs());
        for (int index = 1; index < stages.size(); index++) link(stages.get(index - 1), stages.get(index));
        return stages.toArray(ChaosVkSpirv[]::new);
    }

    private static void addStage(List<ChaosVkSpirv> stages, String label, ChaosGpuShaderSource source, ChaosVkSpirv.Stage stage, boolean writesDepth) {
        if (source != null) stages.add(stage(label, source, stage, writesDepth));
    }

    private static ChaosVkSpirv stage(String label, ChaosGpuShaderSource source, ChaosVkSpirv.Stage stage, boolean writesDepth) {
        if (source.hasSpirv()) return ChaosVkSpirv.precompiled(stage, source.spirv());
        return ChaosVkSpirv.compile(label, source.text(), stage, writesDepth);
    }

    private static void relocate(List<ChaosVkSpirv.Interface> interfaces, ChaosVkSpirv spirv, Map<String, Integer> locations) {
        BitSet used = new BitSet();
        for (int index = 0; index < interfaces.size(); index++) {
            ChaosVkSpirv.Interface entry = interfaces.get(index);
            Integer location = locations.get(entry.name());
            if (location != null) {
                move(interfaces, index, spirv, location);
                used.set(location, location + entry.locations());
            }
        }
        for (int index = 0; index < interfaces.size(); index++) {
            ChaosVkSpirv.Interface entry = interfaces.get(index);
            if (locations.containsKey(entry.name())) continue;
            int location = entry.location();
            while (!used.get(location, location + entry.locations()).isEmpty()) location++;
            if (location != entry.location()) move(interfaces, index, spirv, location);
            used.set(location, location + entry.locations());
        }
    }

    private static void link(ChaosVkSpirv producer, ChaosVkSpirv consumer) {
        BitSet used = new BitSet();
        int next = 0;
        for (ChaosVkSpirv.Interface output : producer.outputs) {
            next = Math.max(next, output.location() + output.locations());
        }
        List<ChaosVkSpirv.Interface> inputs = consumer.inputs;
        boolean[] linked = new boolean[inputs.size()];
        for (int index = 0; index < inputs.size(); index++) {
            ChaosVkSpirv.Interface input = inputs.get(index);
            for (ChaosVkSpirv.Interface output : producer.outputs) {
                if (output.name().equals(input.name())) {
                    move(inputs, index, consumer, output.location());
                    used.set(output.location(), output.location() + input.locations());
                    linked[index] = true;
                    break;
                }
            }
        }
        for (int index = 0; index < inputs.size(); index++) {
            if (linked[index]) continue;
            ChaosVkSpirv.Interface input = inputs.get(index);
            while (!used.get(next, next + input.locations()).isEmpty()) next++;
            move(inputs, index, consumer, next);
            used.set(next, next + input.locations());
            next += input.locations();
        }
    }

    private static void move(List<ChaosVkSpirv.Interface> interfaces, int index, ChaosVkSpirv spirv, int location) {
        ChaosVkSpirv.Interface entry = interfaces.get(index);
        spirv.patch(entry.locationWord(), location);
        interfaces.set(index, new ChaosVkSpirv.Interface(entry.name(), location, entry.locations(), entry.locationWord(), entry.scalar(), entry.components()));
    }

    private void addMembers(ChaosVkSpirv spirv, int block) {
        for (ChaosVkSpirv.Member member : spirv.defaultBlock) {
            Uniform uniform = uniformEntry(member.name());
            uniform.targets.add(new Target(block, member.offset()));
            uniform.scalar = member.scalar();
            uniform.components = member.components();
            uniform.columns = member.columns();
            uniform.count = member.count();
            uniform.arrayStride = member.arrayStride();
            uniform.matrixStride = member.matrixStride();
        }
    }

    private Uniform uniformEntry(String name) {
        int index = this.uniformIndices.getOrDefault(name, -1);
        if (index >= 0) return this.uniforms.get(index);
        Uniform uniform = new Uniform(name);
        this.uniformIndices.put(name, this.uniforms.size());
        this.uniforms.add(uniform);
        return uniform;
    }

    @Override
    public boolean isCompute() {
        return this.compute;
    }

    @Override
    public int uniform(String name) {
        int element = 0;
        String base = name;
        int bracket = name.indexOf('[');
        if (bracket > 0 && name.endsWith("]")) {
            element = Integer.parseInt(name, bracket + 1, name.length() - 1, 10);
            base = name.substring(0, bracket);
        }
        int index = this.uniformIndices.getOrDefault(base, -1);
        if (index < 0 || element > ELEMENT_MASK) return -1;
        return index << ELEMENT_BITS | element;
    }

    @Override
    public List<String> uniformNames() {
        List<String> names = new ArrayList<>(this.uniforms.size());
        for (Uniform uniform : this.uniforms) names.add(uniform.count > 1 ? uniform.name + "[0]" : uniform.name);
        return names;
    }

    void bindBlock(String name, int slot) {
        for (Binding binding : this.bindings) {
            if (binding.kind == ChaosVkSpirv.ResourceKind.UNIFORM_BUFFER && binding.name.equals(name)) {
                binding.slot = slot;
            }
        }
    }

    boolean putInt(int slot, int component, int value) {
        Uniform uniform = resolve(slot);
        if (uniform == null) return false;
        int element = slot & ELEMENT_MASK;
        boolean rebound = false;
        for (Binding sampler : uniform.samplers) {
            int unit = value - element;
            if (sampler.slot != unit) {
                sampler.slot = unit;
                rebound = true;
            }
        }
        if (component >= uniform.components || element >= uniform.count) return rebound;
        int bits = uniform.scalar == ChaosVkSpirv.ScalarType.FLOAT ? Float.floatToRawIntBits(value) : value;
        for (Target target : uniform.targets) {
            store(this.blocks[target.block], target.offset + element * uniform.arrayStride + component * 4, bits);
        }
        return rebound;
    }

    void putFloat(int slot, int component, float value) {
        Uniform uniform = resolve(slot);
        int element = slot & ELEMENT_MASK;
        if (uniform == null || component >= uniform.components * uniform.columns || element >= uniform.count) return;
        int column = component / uniform.components;
        int row = component % uniform.components;
        int bits = uniform.scalar == ChaosVkSpirv.ScalarType.FLOAT ? Float.floatToRawIntBits(value) : (int) value;
        for (Target target : uniform.targets) {
            store(this.blocks[target.block], target.offset + element * uniform.arrayStride + column * uniform.matrixStride + row * 4, bits);
        }
    }

    private void store(ByteBuffer block, int offset, int bits) {
        if (block.getInt(offset) != bits) {
            block.putInt(offset, bits);
            this.blocksDirty = true;
        }
    }

    void putFloats(int slot, FloatBuffer values, int componentsPerElement) {
        Uniform uniform = resolve(slot);
        if (uniform == null) return;
        int first = slot & ELEMENT_MASK;
        int position = values.position();
        int elements = values.remaining() / componentsPerElement;
        for (int element = 0; element < elements; element++) {
            for (int component = 0; component < componentsPerElement; component++) {
                int clampedElement = Math.min(first + element, ELEMENT_MASK);
                float value = values.get(position + element * componentsPerElement + component);
                putFloat(slot - (slot & ELEMENT_MASK) + clampedElement, component, value);
            }
        }
    }

    private Uniform resolve(int slot) {
        if (slot < 0) return null;
        int index = slot >>> ELEMENT_BITS;
        return index < this.uniforms.size() ? this.uniforms.get(index) : null;
    }

    Variant variant(int[] key, int length) {
        this.probe.set(key, length);
        Variant found = this.variants.get(this.probe);
        if (found == null) {
            found = new Variant();
            found.set(key, length);
            this.variants.put(found, found);
        }
        return found;
    }

    long graphics(Variant variant) {
        if (variant.handle != 0L) return variant.handle;
        if (variant.warming != null) {
            variant.handle = variant.warming.join();
            variant.warming = null;
            return variant.handle;
        }
        variant.handle = createGraphics(variant.key);
        int[][] knownKeys = this.variants.keySet()
                .stream()
                .filter(known -> known.handle != 0L || known.warming != null)
                .map(known -> known.key)
                .toArray(int[][]::new);
        KNOWN_VARIANTS.put(this.identity, knownKeys);
        return variant.handle;
    }

    private static String identity(ChaosVkSpirv[] stages) {
        MessageDigest digest = ChaosDigests.sha256();
        for (ChaosVkSpirv stage : stages) {
            ByteBuffer bytes = ByteBuffer.allocate(stage.words.length * Integer.BYTES).order(ByteOrder.LITTLE_ENDIAN);
            bytes.asIntBuffer().put(stage.words);
            digest.update(bytes);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private long createGraphics(int[] key) {
        ChaosVkDevice device = this.owner.device;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSpecializationInfo specialization = specializationInfo(stack, true, key[KEY_REVERSED_Z]);
            VkPipelineShaderStageCreateInfo.Buffer stages = VkPipelineShaderStageCreateInfo.calloc(this.modules.length, stack);
            for (int stage = 0; stage < this.modules.length; stage++) {
                stages.get(stage)
                        .sType$Default()
                        .stage(this.stageBits[stage])
                        .module(this.modules[stage])
                        .pName(stack.UTF8("main"))
                        .pSpecializationInfo(specialization);
            }
            int colorCount = key[KEY_COLOR_COUNT];
            VkPipelineVertexInputStateCreateInfo vertexInput = vertexInputState(stack, key, KEY_HEADER + colorCount * 3);
            VkPipelineInputAssemblyStateCreateInfo assembly = VkPipelineInputAssemblyStateCreateInfo.calloc(stack).sType$Default().topology(this.tessellated ? VK10.VK_PRIMITIVE_TOPOLOGY_PATCH_LIST : key[KEY_TOPOLOGY]);
            VkPipelineRasterizationStateCreateInfo rasterization = VkPipelineRasterizationStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .polygonMode(VK10.VK_POLYGON_MODE_FILL)
                    .cullMode(key[KEY_CULL])
                    .frontFace(VK10.VK_FRONT_FACE_CLOCKWISE)
                    .depthBiasEnable(key[KEY_DEPTH_BIAS] != 0)
                    .rasterizerDiscardEnable(key[KEY_DISCARD] != 0)
                    .lineWidth(1.0f);
            VkPipelineDepthStencilStateCreateInfo depth = VkPipelineDepthStencilStateCreateInfo.calloc(stack)
                    .sType$Default()
                    .depthTestEnable(key[KEY_DEPTH_TEST] != 0)
                    .depthWriteEnable(key[KEY_DEPTH_WRITE] != 0)
                    .depthCompareOp(key[KEY_DEPTH_COMPARE]);
            VkPipelineColorBlendAttachmentState.Buffer blends = VkPipelineColorBlendAttachmentState.calloc(colorCount, stack);
            IntBuffer formats = stack.mallocInt(colorCount);
            fillColorAttachments(key, colorCount, blends, formats);
            VkPipelineColorBlendStateCreateInfo colorBlend = VkPipelineColorBlendStateCreateInfo.calloc(stack).sType$Default().pAttachments(blends);
            VkPipelineRenderingCreateInfoKHR rendering = VkPipelineRenderingCreateInfoKHR.calloc(stack).sType$Default().pColorAttachmentFormats(formats).depthAttachmentFormat(key[KEY_DEPTH_FORMAT]);
            VkPipelineViewportStateCreateInfo viewport = VkPipelineViewportStateCreateInfo.calloc(stack).sType$Default().viewportCount(1).scissorCount(1);
            VkPipelineMultisampleStateCreateInfo multisample = VkPipelineMultisampleStateCreateInfo.calloc(stack).sType$Default().rasterizationSamples(VK10.VK_SAMPLE_COUNT_1_BIT);
            VkPipelineDynamicStateCreateInfo dynamicState = VkPipelineDynamicStateCreateInfo.calloc(stack).sType$Default().pDynamicStates(stack.ints(VK10.VK_DYNAMIC_STATE_VIEWPORT, VK10.VK_DYNAMIC_STATE_SCISSOR, VK10.VK_DYNAMIC_STATE_DEPTH_BIAS));
            VkGraphicsPipelineCreateInfo.Buffer pipelineInfo = VkGraphicsPipelineCreateInfo.calloc(1, stack)
                    .sType$Default()
                    .pNext(rendering)
                    .pStages(stages)
                    .pVertexInputState(vertexInput)
                    .pInputAssemblyState(assembly)
                    .pViewportState(viewport)
                    .pRasterizationState(rasterization)
                    .pMultisampleState(multisample)
                    .pDepthStencilState(depth)
                    .pColorBlendState(colorBlend)
                    .pDynamicState(dynamicState)
                    .layout(this.layout);
            if (this.tessellated) {
                pipelineInfo.pTessellationState(VkPipelineTessellationStateCreateInfo.calloc(stack).sType$Default().patchControlPoints(PATCH_CONTROL_POINTS));
            }
            LongBuffer pipelineHandle = stack.mallocLong(1);
            device.check(VK10.vkCreateGraphicsPipelines(device.vk, device.pipelineCache, pipelineInfo, null, pipelineHandle), "create graphics pipeline '" + this.label + "'");
            device.pipelineCacheDirty = true;
            device.label(VK10.VK_OBJECT_TYPE_PIPELINE, pipelineHandle.get(0), this.label);
            return pipelineHandle.get(0);
        }
    }

    private static VkPipelineVertexInputStateCreateInfo vertexInputState(MemoryStack stack, int[] key, int keyOffset) {
        int cursor = keyOffset;
        int bindingCount = key[cursor++];
        VkVertexInputBindingDescription.Buffer vertexBindings = VkVertexInputBindingDescription.calloc(bindingCount, stack);
        VkVertexInputBindingDivisorDescriptionEXT.Buffer divisors = VkVertexInputBindingDivisorDescriptionEXT.calloc(bindingCount, stack);
        int divisorCount = 0;
        for (int binding = 0; binding < bindingCount; binding++) {
            int stride = key[cursor++];
            int divisor = key[cursor++];
            vertexBindings.get(binding)
                    .binding(binding)
                    .stride(stride)
                    .inputRate(divisor > 0 ? VK10.VK_VERTEX_INPUT_RATE_INSTANCE : VK10.VK_VERTEX_INPUT_RATE_VERTEX);
            if (divisor > 1) divisors.get(divisorCount++).binding(binding).divisor(divisor);
        }
        int attributeCount = key[cursor++];
        VkVertexInputAttributeDescription.Buffer attributes = VkVertexInputAttributeDescription.calloc(attributeCount, stack);
        for (int attribute = 0; attribute < attributeCount; attribute++) {
            attributes.get(attribute)
                    .location(key[cursor++])
                    .binding(key[cursor++])
                    .format(key[cursor++])
                    .offset(0);
        }
        VkPipelineVertexInputStateCreateInfo vertexInput = VkPipelineVertexInputStateCreateInfo.calloc(stack).sType$Default().pVertexBindingDescriptions(vertexBindings).pVertexAttributeDescriptions(attributes);
        if (divisorCount > 0) {
            vertexInput.pNext(VkPipelineVertexInputDivisorStateCreateInfoEXT.calloc(stack).sType$Default().pVertexBindingDivisors(divisors.limit(divisorCount)));
        }
        return vertexInput;
    }

    private static void fillColorAttachments(int[] key, int colorCount, VkPipelineColorBlendAttachmentState.Buffer blends, IntBuffer formats) {
        for (int color = 0; color < colorCount; color++) {
            int base = KEY_HEADER + color * 3;
            formats.put(color, key[base]);
            int blend = key[base + 1];
            VkPipelineColorBlendAttachmentState attachment = blends.get(color).colorWriteMask(key[base + 2]);
            if (blend != 0) {
                attachment.blendEnable(true)
                        .srcColorBlendFactor(blend & 0xFF)
                        .dstColorBlendFactor(blend >>> 8 & 0xFF)
                        .srcAlphaBlendFactor(blend >>> 16 & 0xFF)
                        .dstAlphaBlendFactor(blend >>> 24 & 0x7F)
                        .colorBlendOp(VK10.VK_BLEND_OP_ADD)
                        .alphaBlendOp(VK10.VK_BLEND_OP_ADD);
            }
        }
    }

    @Override
    void onClose() {
        ChaosVkDevice device = this.owner.device;
        for (Variant variant : this.variants.keySet()) {
            if (variant.warming != null) {
                variant.handle = variant.warming.join();
                variant.warming = null;
            }
        }
        long[] handles = this.variants.keySet()
                .stream()
                .mapToLong(variant -> variant.handle)
                .filter(handle -> handle != 0L)
                .toArray();
        long compute = this.computePipeline;
        long[] shaderModules = this.modules;
        long pipelineLayout = this.layout;
        long descriptorLayout = this.setLayout;
        ByteBuffer[] memory = this.blocks;
        this.variants.clear();
        device.destroyLater(() -> {
            for (long handle : handles) VK10.vkDestroyPipeline(device.vk, handle, null);
            if (compute != 0L) VK10.vkDestroyPipeline(device.vk, compute, null);
            for (long module : shaderModules) VK10.vkDestroyShaderModule(device.vk, module, null);
            VK10.vkDestroyPipelineLayout(device.vk, pipelineLayout, null);
            VK10.vkDestroyDescriptorSetLayout(device.vk, descriptorLayout, null);
            for (ByteBuffer block : memory) {
                if (block != null) MemoryUtil.memFree(block);
            }
        });
    }
}
