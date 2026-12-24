//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.core.util.ChaosDigests;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.shaderc.Shaderc;
import org.lwjgl.vulkan.VK10;

final class ChaosVkSpirv {
    private static final Pattern VERSION = Pattern.compile("^\\s*#version\\s+(\\d+)[^\\n]*", Pattern.MULTILINE);
    private static final Pattern EXTENSION = Pattern.compile("^\\s*#extension[^\\n]*", Pattern.MULTILINE);
    private static final Pattern MAIN = Pattern.compile("\\bvoid\\s+main\\s*\\(\\s*(void)?\\s*\\)");
    private static final Pattern INSTANCE_ID = Pattern.compile("\\bgl_InstanceID\\b");
    private static final Pattern VERTEX_ID = Pattern.compile("\\bgl_VertexID\\b");
    private static final Pattern EXPLICIT_BINDING = Pattern.compile("\\blayout\\s*\\([^)]*\\bbinding\\s*=[^)]*\\)([^;{]*)[;{]");
    private static final Pattern DECLARED_NAME = Pattern.compile("(\\w+)\\s*(\\[[^]]*]\\s*)*$");
    private static final int DRAW_PARAMETERS_VERSION = 450;
    private static final String DEPTH_TO_VULKAN = """

            layout(constant_id = 0) const bool chaos_ReversedZ = false;
            void chaos_DepthToVulkan() {
                gl_Position.z = chaos_ReversedZ ? (gl_Position.w - gl_Position.z) * 0.5 : (gl_Position.z + gl_Position.w) * 0.5;
            }
            """;

    private static final int HEADER_WORDS = 5;
    private static final Map<String, int[]> COMPILED_WORDS = new ConcurrentHashMap<>();

    private static final int OP_NAME = 5;
    private static final int OP_MEMBER_NAME = 6;
    private static final int OP_ENTRY_POINT = 15;
    private static final int OP_TYPE_BOOL = 20;
    private static final int OP_TYPE_INT = 21;
    private static final int OP_TYPE_FLOAT = 22;
    private static final int OP_TYPE_VECTOR = 23;
    private static final int OP_TYPE_MATRIX = 24;
    private static final int OP_TYPE_IMAGE = 25;
    private static final int OP_TYPE_SAMPLED_IMAGE = 27;
    private static final int OP_TYPE_ARRAY = 28;
    private static final int OP_TYPE_RUNTIME_ARRAY = 29;
    private static final int OP_TYPE_STRUCT = 30;
    private static final int OP_TYPE_POINTER = 32;
    private static final int OP_CONSTANT = 43;
    private static final int OP_FUNCTION = 54;
    private static final int OP_FUNCTION_END = 56;
    private static final int OP_VARIABLE = 59;
    private static final int OP_DECORATE = 71;
    private static final int OP_MEMBER_DECORATE = 72;

    private static final int DECORATION_BLOCK = 2;
    private static final int DECORATION_BUFFER_BLOCK = 3;
    private static final int DECORATION_ARRAY_STRIDE = 6;
    private static final int DECORATION_MATRIX_STRIDE = 7;
    private static final int DECORATION_BUILT_IN = 11;
    private static final int DECORATION_PATCH = 15;
    private static final int DECORATION_NON_WRITABLE = 24;
    private static final int DECORATION_LOCATION = 30;
    private static final int DECORATION_BINDING = 33;
    private static final int DECORATION_DESCRIPTOR_SET = 34;
    private static final int DECORATION_OFFSET = 35;

    private static final int STORAGE_UNIFORM_CONSTANT = 0;
    private static final int STORAGE_INPUT = 1;
    private static final int STORAGE_UNIFORM = 2;
    private static final int STORAGE_OUTPUT = 3;
    private static final int STORAGE_STORAGE_BUFFER = 12;

    static final int DIM_1D = 0;
    static final int DIM_3D = 2;
    static final int DIM_CUBE = 3;
    static final int DIM_BUFFER = 5;
    private static final int IMAGE_STORAGE = 2;
    private static final int IMAGE_DEPTH = 1;

    static final String DEFAULT_BLOCK = "gl_DefaultUniformBlock";
    static final int AUTO_BINDING = 1000;

    enum Stage {
        VERTEX(Shaderc.shaderc_vertex_shader, VK10.VK_SHADER_STAGE_VERTEX_BIT, ChaosVkDevice.STAGE_VERTEX),
        TESS_CONTROL(Shaderc.shaderc_tess_control_shader, VK10.VK_SHADER_STAGE_TESSELLATION_CONTROL_BIT, ChaosVkDevice.STAGE_TESS_CONTROL),
        TESS_EVALUATION(Shaderc.shaderc_tess_evaluation_shader, VK10.VK_SHADER_STAGE_TESSELLATION_EVALUATION_BIT, ChaosVkDevice.STAGE_TESS_EVALUATION),
        GEOMETRY(Shaderc.shaderc_geometry_shader, VK10.VK_SHADER_STAGE_GEOMETRY_BIT, ChaosVkDevice.STAGE_GEOMETRY),
        FRAGMENT(Shaderc.shaderc_fragment_shader, VK10.VK_SHADER_STAGE_FRAGMENT_BIT, ChaosVkDevice.STAGE_FRAGMENT),
        COMPUTE(Shaderc.shaderc_compute_shader, VK10.VK_SHADER_STAGE_COMPUTE_BIT, ChaosVkDevice.STAGE_COMPUTE);

        final int shadercKind;
        final int vkBit;
        final long syncStage;

        Stage(int shadercKind, int vkBit, long syncStage) {
            this.shadercKind = shadercKind;
            this.vkBit = vkBit;
            this.syncStage = syncStage;
        }

        boolean arrayedInputs() {
            return this == TESS_CONTROL || this == TESS_EVALUATION || this == GEOMETRY;
        }
    }

    enum ResourceKind {
        SAMPLED(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER),
        TEXEL_BUFFER(VK10.VK_DESCRIPTOR_TYPE_UNIFORM_TEXEL_BUFFER),
        STORAGE_IMAGE(VK10.VK_DESCRIPTOR_TYPE_STORAGE_IMAGE),
        STORAGE_TEXEL_BUFFER(VK10.VK_DESCRIPTOR_TYPE_STORAGE_TEXEL_BUFFER),
        UNIFORM_BUFFER(VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER),
        STORAGE_BUFFER(VK10.VK_DESCRIPTOR_TYPE_STORAGE_BUFFER),
        DEFAULT_BLOCK(VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER);

        final int descriptorType;

        ResourceKind(int descriptorType) {
            this.descriptorType = descriptorType;
        }

        boolean isUnit() {
            return this == SAMPLED || this == TEXEL_BUFFER || this == STORAGE_IMAGE || this == STORAGE_TEXEL_BUFFER;
        }
    }

    enum ScalarType {
        FLOAT,
        INT,
        UINT
    }

    record Resource(ResourceKind kind, String name, int binding, boolean autoBound, int count, int dim, boolean arrayed, ScalarType scalar, boolean writes, boolean compares, int bindingWord, int setWord) {
    }

    record Interface(String name, int location, int locations, int locationWord, ScalarType scalar, int components) {
    }

    record Member(String name, int offset, ScalarType scalar, int components, int columns, int count, int arrayStride, int matrixStride) {
    }

    final Stage stage;
    final int[] words;
    final List<Resource> resources = new ArrayList<>();
    final List<Interface> inputs = new ArrayList<>();
    final List<Interface> outputs = new ArrayList<>();
    final List<Member> defaultBlock = new ArrayList<>();
    int defaultBlockSize;

    private final Int2ObjectOpenHashMap<String> names = new Int2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<String> memberNames = new Long2ObjectOpenHashMap<>();
    private final Int2ObjectOpenHashMap<int[]> types = new Int2ObjectOpenHashMap<>();
    private final Int2IntOpenHashMap constants = new Int2IntOpenHashMap();
    private final Int2IntOpenHashMap bindingWords = new Int2IntOpenHashMap();
    private final Int2IntOpenHashMap setWords = new Int2IntOpenHashMap();
    private final Int2IntOpenHashMap locationWords = new Int2IntOpenHashMap();
    private final Int2IntOpenHashMap arrayStrides = new Int2IntOpenHashMap();
    private final Int2IntOpenHashMap blockKinds = new Int2IntOpenHashMap();
    private final Int2IntOpenHashMap builtIns = new Int2IntOpenHashMap();
    private final Int2IntOpenHashMap patches = new Int2IntOpenHashMap();
    private final Int2IntOpenHashMap nonWritables = new Int2IntOpenHashMap();
    private final Int2IntOpenHashMap nonWritableMembers = new Int2IntOpenHashMap();
    private final Long2IntOpenHashMap memberOffsets = new Long2IntOpenHashMap();
    private final Long2IntOpenHashMap memberMatrixStrides = new Long2IntOpenHashMap();
    private final Int2IntOpenHashMap memberBuiltIns = new Int2IntOpenHashMap();
    private final IntOpenHashSet referencedIds = new IntOpenHashSet();
    private final Predicate<String> explicitBindings;

    private ChaosVkSpirv(Stage stage, int[] words, Predicate<String> explicitBindings) {
        this.stage = stage;
        this.words = words;
        this.explicitBindings = explicitBindings;
        parse();
    }

    static ChaosVkSpirv compile(String label, String source, Stage stage, boolean writesDepth) {
        String prepared = prepare(source, stage, writesDepth);
        String key = compiledKey(prepared, stage);
        int[] words = COMPILED_WORDS.get(key);
        if (words == null) {
            words = compileWords(label, prepared, stage);
            COMPILED_WORDS.put(key, words);
        }
        return new ChaosVkSpirv(stage, words.clone(), explicitBindings(source)::contains);
    }

    /** A module compiled ahead of time; every binding it declares is explicit. */
    static ChaosVkSpirv precompiled(Stage stage, int[] words) {
        return new ChaosVkSpirv(stage, words.clone(), name -> true);
    }

    private static int[] compileWords(String label, String prepared, Stage stage) {
        long compiler = Shaderc.shaderc_compiler_initialize();
        long options = Shaderc.shaderc_compile_options_initialize();
        long result = 0L;
        ByteBuffer sourceText = MemoryUtil.memUTF8(prepared, false);
        ByteBuffer labelText = MemoryUtil.memUTF8(label);
        ByteBuffer entryPoint = MemoryUtil.memUTF8("main");
        try {
            Shaderc.shaderc_compile_options_set_target_env(options, Shaderc.shaderc_target_env_vulkan, Shaderc.shaderc_env_version_vulkan_1_2);
            Shaderc.shaderc_compile_options_set_vulkan_rules_relaxed(options, true);
            Shaderc.shaderc_compile_options_set_auto_bind_uniforms(options, true);
            for (int kind = Shaderc.shaderc_uniform_kind_image; kind <= Shaderc.shaderc_uniform_kind_unordered_access_view; kind++) {
                Shaderc.shaderc_compile_options_set_binding_base(options, kind, AUTO_BINDING);
            }
            Shaderc.shaderc_compile_options_set_auto_map_locations(options, true);
            Shaderc.shaderc_compile_options_set_optimization_level(options, Shaderc.shaderc_optimization_level_zero);
            Shaderc.shaderc_compile_options_add_macro_definition(options, "CHAOS_VULKAN", "1");
            result = Shaderc.shaderc_compile_into_spv(compiler, sourceText, stage.shadercKind, labelText, entryPoint, options);
            if (Shaderc.shaderc_result_get_compilation_status(result) != Shaderc.shaderc_compilation_status_success) {
                throw new IllegalStateException("Failed to compile " + stage + " shader '" + label + "': " + Shaderc.shaderc_result_get_error_message(result));
            }
            IntBuffer view = Shaderc.shaderc_result_get_bytes(result).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
            int[] words = new int[view.remaining()];
            view.get(words);
            return words;
        } finally {
            if (result != 0L) Shaderc.shaderc_result_release(result);
            Shaderc.shaderc_compile_options_release(options);
            Shaderc.shaderc_compiler_release(compiler);
            MemoryUtil.memFree(entryPoint);
            MemoryUtil.memFree(labelText);
            MemoryUtil.memFree(sourceText);
        }
    }

    private static String compiledKey(String prepared, Stage stage) {
        MessageDigest digest = ChaosDigests.sha256();
        digest.update(stage.name().getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest.digest(prepared.getBytes(StandardCharsets.UTF_8)));
    }

    private static Set<String> explicitBindings(String source) {
        Set<String> names = new HashSet<>();
        Matcher declaration = EXPLICIT_BINDING.matcher(source);
        while (declaration.find()) {
            Matcher name = DECLARED_NAME.matcher(declaration.group(1).trim());
            if (name.find()) names.add(name.group(1));
        }
        return names;
    }

    static String prepare(String source, Stage stage, boolean writesDepth) {
        String prepared = drawParameters(VERTEX_ID.matcher(source).replaceAll("gl_VertexIndex"));
        if (!writesDepth) return prepared;
        if (stage == Stage.GEOMETRY) {
            return insertPreamble(prepared, DEPTH_TO_VULKAN + "#define EmitVertex() chaos_DepthToVulkan(); EmitVertex()\n");
        }
        return MAIN.matcher(prepared).replaceFirst("void chaos_main()") + DEPTH_TO_VULKAN + "void main() {\n    chaos_main();\n    chaos_DepthToVulkan();\n}\n";
    }

    private static String drawParameters(String source) {
        if (!source.contains("gl_InstanceID") && !source.contains("gl_BaseInstanceARB")) return source;
        String rewritten = INSTANCE_ID.matcher(source).replaceAll("(gl_InstanceIndex - gl_BaseInstanceARB)");
        String extension = "\n#extension GL_ARB_shader_draw_parameters : require";
        Matcher version = VERSION.matcher(rewritten);
        if (!version.find()) return "#version " + DRAW_PARAMETERS_VERSION + " core" + extension + "\n" + rewritten;
        String line = Integer.parseInt(version.group(1)) >= DRAW_PARAMETERS_VERSION ? version.group().trim() : "#version " + DRAW_PARAMETERS_VERSION + " core";
        return rewritten.substring(0, version.start()) + line + extension + rewritten.substring(version.end());
    }

    private static String insertPreamble(String source, String preamble) {
        int end = 0;
        Matcher version = VERSION.matcher(source);
        if (version.find()) end = version.end();
        Matcher extension = EXTENSION.matcher(source);
        while (extension.find()) end = Math.max(end, extension.end());
        return source.substring(0, end) + preamble + source.substring(end);
    }

    void patch(int word, int value) {
        this.words[word] = value;
    }

    private void parse() {
        List<int[]> variables = new ArrayList<>();
        boolean isInFunction = false;
        int index = HEADER_WORDS;
        while (index < this.words.length) {
            int instruction = this.words[index];
            int opcode = instruction & 0xFFFF;
            int count = instruction >>> 16;
            if (isInFunction) {
                for (int operand = 1; operand < count; operand++) this.referencedIds.add(this.words[index + operand]);
            }
            switch (opcode) {
                case OP_NAME -> this.names.put(this.words[index + 1], string(index + 2));
                case OP_MEMBER_NAME -> this.memberNames.put(member(this.words[index + 1], this.words[index + 2]), string(index + 3));
                case OP_DECORATE -> decorate(index);
                case OP_MEMBER_DECORATE -> memberDecorate(index);
                case OP_TYPE_BOOL, OP_TYPE_INT, OP_TYPE_FLOAT, OP_TYPE_VECTOR, OP_TYPE_MATRIX, OP_TYPE_IMAGE, OP_TYPE_SAMPLED_IMAGE, OP_TYPE_ARRAY, OP_TYPE_RUNTIME_ARRAY, OP_TYPE_STRUCT, OP_TYPE_POINTER -> {
                    int[] type = new int[count - 1];
                    type[0] = opcode;
                    System.arraycopy(this.words, index + 2, type, 1, count - 2);
                    this.types.put(this.words[index + 1], type);
                }
                case OP_CONSTANT -> this.constants.put(this.words[index + 2], this.words[index + 3]);
                case OP_VARIABLE -> variables.add(new int[] {this.words[index + 1], this.words[index + 2], this.words[index + 3]});
                case OP_FUNCTION -> isInFunction = true;
                case OP_FUNCTION_END -> isInFunction = false;
                default -> {
                }
            }
            index += count;
        }
        for (int[] variable : variables) reflect(variable[1], variable[0], variable[2]);
    }

    private void decorate(int index) {
        int target = this.words[index + 1];
        switch (this.words[index + 2]) {
            case DECORATION_BINDING -> this.bindingWords.put(target, index + 3);
            case DECORATION_DESCRIPTOR_SET -> this.setWords.put(target, index + 3);
            case DECORATION_LOCATION -> this.locationWords.put(target, index + 3);
            case DECORATION_ARRAY_STRIDE -> this.arrayStrides.put(target, this.words[index + 3]);
            case DECORATION_BLOCK, DECORATION_BUFFER_BLOCK -> this.blockKinds.put(target, this.words[index + 2]);
            case DECORATION_BUILT_IN -> this.builtIns.put(target, 1);
            case DECORATION_PATCH -> this.patches.put(target, 1);
            case DECORATION_NON_WRITABLE -> this.nonWritables.put(target, 1);
            default -> {
            }
        }
    }

    private void memberDecorate(int index) {
        long key = member(this.words[index + 1], this.words[index + 2]);
        switch (this.words[index + 3]) {
            case DECORATION_OFFSET -> this.memberOffsets.put(key, this.words[index + 4]);
            case DECORATION_MATRIX_STRIDE -> this.memberMatrixStrides.put(key, this.words[index + 4]);
            case DECORATION_BUILT_IN -> this.memberBuiltIns.put(this.words[index + 1], 1);
            case DECORATION_NON_WRITABLE -> this.nonWritableMembers.addTo(this.words[index + 1], 1);
            default -> {
            }
        }
    }

    private void reflect(int id, int pointerType, int storage) {
        int[] pointer = this.types.get(pointerType);
        int pointee = pointer[2];
        switch (storage) {
            case STORAGE_INPUT, STORAGE_OUTPUT -> reflectInterface(id, pointee, storage == STORAGE_INPUT);
            case STORAGE_UNIFORM_CONSTANT -> reflectOpaque(id, pointee);
            case STORAGE_UNIFORM, STORAGE_STORAGE_BUFFER -> reflectBlock(id, pointee, storage);
            default -> {
            }
        }
    }

    private void reflectInterface(int id, int type, boolean input) {
        if (this.builtIns.containsKey(id) || !this.locationWords.containsKey(id)) return;
        boolean arrayed = this.patches.get(id) == 0 && (input ? this.stage.arrayedInputs() : this.stage == Stage.TESS_CONTROL);
        int element = arrayed && this.types.get(type)[0] == OP_TYPE_ARRAY ? this.types.get(type)[1] : type;
        int[] base = this.types.get(element);
        if (base[0] == OP_TYPE_STRUCT && this.memberBuiltIns.containsKey(element)) return;
        boolean blockElement = base[0] == OP_TYPE_STRUCT && this.blockKinds.containsKey(element);
        String name = this.names.getOrDefault(blockElement ? element : id, "");
        int locationWord = this.locationWords.get(id);
        Interface entry = new Interface(name, this.words[locationWord], locations(element), locationWord, scalarOf(element), components(element));
        (input ? this.inputs : this.outputs).add(entry);
    }

    private void reflectOpaque(int id, int type) {
        if (!this.referencedIds.contains(id)) return;
        int count = 1;
        int[] resolved = this.types.get(type);
        if (resolved[0] == OP_TYPE_ARRAY) {
            count = this.constants.get(resolved[2]);
            type = resolved[1];
            resolved = this.types.get(type);
        }
        ResourceKind kind;
        int dim;
        int sampledType;
        boolean arrayed;
        boolean compares = false;
        if (resolved[0] == OP_TYPE_SAMPLED_IMAGE) {
            int[] image = this.types.get(resolved[1]);
            dim = image[2];
            arrayed = image[4] != 0;
            sampledType = image[1];
            compares = image[3] == IMAGE_DEPTH;
            kind = dim == DIM_BUFFER ? ResourceKind.TEXEL_BUFFER : ResourceKind.SAMPLED;
        } else if (resolved[0] == OP_TYPE_IMAGE) {
            if (resolved[6] != IMAGE_STORAGE) return;
            dim = resolved[2];
            arrayed = resolved[4] != 0;
            sampledType = resolved[1];
            kind = dim == DIM_BUFFER ? ResourceKind.STORAGE_TEXEL_BUFFER : ResourceKind.STORAGE_IMAGE;
        } else {
            return;
        }
        boolean storage = kind == ResourceKind.STORAGE_IMAGE || kind == ResourceKind.STORAGE_TEXEL_BUFFER;
        boolean writes = storage && !this.nonWritables.containsKey(id);
        addResource(kind, this.names.getOrDefault(id, ""), id, count, dim, arrayed, scalarOf(sampledType), writes, compares);
    }

    private void reflectBlock(int id, int type, int storage) {
        int count = 1;
        int[] resolved = this.types.get(type);
        if (resolved[0] == OP_TYPE_ARRAY) {
            count = this.constants.get(resolved[2]);
            type = resolved[1];
        }
        String blockName = this.names.getOrDefault(type, "");
        boolean storageBlock = storage == STORAGE_STORAGE_BUFFER || this.blockKinds.get(type) == DECORATION_BUFFER_BLOCK;
        if (!storageBlock && DEFAULT_BLOCK.equals(blockName)) {
            flatten(type, "", 0);
            this.defaultBlockSize = Math.max(16, (size(type) + 15) & ~15);
            addResource(ResourceKind.DEFAULT_BLOCK, blockName, id, 1, -1, false, ScalarType.FLOAT, false, false);
            return;
        }
        boolean writes = storageBlock && this.nonWritableMembers.get(type) < this.types.get(type).length - 1;
        ResourceKind blockKind = storageBlock ? ResourceKind.STORAGE_BUFFER : ResourceKind.UNIFORM_BUFFER;
        addResource(blockKind, blockName, id, count, -1, false, ScalarType.FLOAT, writes, false);
    }

    private void addResource(ResourceKind kind, String name, int id, int count, int dim, boolean arrayed, ScalarType scalar, boolean writes, boolean compares) {
        int bindingWord = this.bindingWords.getOrDefault(id, -1);
        int setWord = this.setWords.getOrDefault(id, -1);
        if (bindingWord < 0 || setWord < 0) {
            throw new IllegalStateException("SPIR-V resource '" + name + "' has no descriptor binding");
        }
        int binding = this.words[bindingWord];
        boolean autoBound = !this.explicitBindings.test(name);
        if (!autoBound && binding >= AUTO_BINDING) binding -= AUTO_BINDING;
        this.resources.add(new Resource(kind, name, binding, autoBound, count, dim, arrayed, scalar, writes, compares, bindingWord, setWord));
    }

    private void flatten(int struct, String prefix, int baseOffset) {
        int[] type = this.types.get(struct);
        for (int member = 0; member < type.length - 1; member++) {
            long key = member(struct, member);
            String name = prefix + this.memberNames.getOrDefault(key, "");
            int offset = baseOffset + this.memberOffsets.get(key);
            int memberType = type[member + 1];
            int[] resolved = this.types.get(memberType);
            int count = 1;
            int stride = 0;
            int element = memberType;
            if (resolved[0] == OP_TYPE_ARRAY) {
                count = this.constants.get(resolved[2]);
                stride = this.arrayStrides.get(memberType);
                element = resolved[1];
            }
            int[] elementType = this.types.get(element);
            if (elementType[0] == OP_TYPE_STRUCT) {
                if (resolved[0] == OP_TYPE_ARRAY) {
                    for (int i = 0; i < count; i++) flatten(element, name + "[" + i + "].", offset + i * stride);
                } else {
                    flatten(element, name + ".", offset);
                }
                continue;
            }
            int columns = elementType[0] == OP_TYPE_MATRIX ? elementType[2] : 1;
            this.defaultBlock.add(new Member(name, offset, scalarOf(element), components(element), columns, count, stride, this.memberMatrixStrides.getOrDefault(key, 16)));
        }
    }

    private int size(int typeId) {
        int[] type = this.types.get(typeId);
        return switch (type[0]) {
            case OP_TYPE_BOOL, OP_TYPE_INT, OP_TYPE_FLOAT -> 4;
            case OP_TYPE_VECTOR -> 4 * type[2];
            case OP_TYPE_MATRIX -> 16 * type[2];
            case OP_TYPE_ARRAY -> this.constants.get(type[2]) * this.arrayStrides.getOrDefault(typeId, size(type[1]));
            case OP_TYPE_STRUCT -> {
                int end = 0;
                for (int member = 0; member < type.length - 1; member++) {
                    end = Math.max(end, this.memberOffsets.get(member(typeId, member)) + size(type[member + 1]));
                }
                yield end;
            }
            default -> 0;
        };
    }

    private int locations(int typeId) {
        int[] type = this.types.get(typeId);
        return switch (type[0]) {
            case OP_TYPE_MATRIX -> type[2];
            case OP_TYPE_ARRAY -> this.constants.get(type[2]) * locations(type[1]);
            case OP_TYPE_STRUCT -> {
                int total = 0;
                for (int member = 1; member < type.length; member++) total += locations(type[member]);
                yield total;
            }
            default -> 1;
        };
    }

    private int components(int typeId) {
        int[] type = this.types.get(typeId);
        return switch (type[0]) {
            case OP_TYPE_VECTOR -> type[2];
            case OP_TYPE_MATRIX -> components(type[1]);
            default -> 1;
        };
    }

    private ScalarType scalarOf(int typeId) {
        int[] type = this.types.get(typeId);
        return switch (type[0]) {
            case OP_TYPE_INT -> type[2] == 0 ? ScalarType.UINT : ScalarType.INT;
            case OP_TYPE_BOOL -> ScalarType.UINT;
            case OP_TYPE_VECTOR, OP_TYPE_MATRIX, OP_TYPE_ARRAY -> scalarOf(type[1]);
            default -> ScalarType.FLOAT;
        };
    }

    private String string(int start) {
        StringBuilder builder = new StringBuilder();
        for (int index = start; index < this.words.length; index++) {
            int word = this.words[index];
            for (int shift = 0; shift < 32; shift += 8) {
                int character = (word >>> shift) & 0xFF;
                if (character == 0) return builder.toString();
                builder.append((char) character);
            }
        }
        return builder.toString();
    }

    private static long member(int struct, int member) {
        return ((long) struct << 32) | (member & 0xFFFFFFFFL);
    }
}
