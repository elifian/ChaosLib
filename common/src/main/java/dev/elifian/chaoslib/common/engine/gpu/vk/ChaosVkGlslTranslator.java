package dev.elifian.chaoslib.common.engine.gpu.vk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ChaosVkGlslTranslator {
    static final int UNIFORM_BLOCK_BASE = 32;
    static final int SAMPLER_BASE = 48;
    static final int LOOSE_UNIFORM_BINDING = 63;
    static final int IMAGE_BASE = 64;
    static final String LOOSE_UNIFORM_BLOCK = "ChaosVkUniforms";

    private static final Pattern DEFINE = Pattern.compile("^[ \\t]*#[ \\t]*define[ \\t]+(\\w+)[ \\t]+(-?\\d+)[ \\t]*$",
            Pattern.MULTILINE);
    private static final Pattern STORAGE_BLOCK = Pattern.compile(
            "^([ \\t]*)layout[ \\t]*\\(([^)]*)\\)([ \\t]*(?:(?:readonly|writeonly|coherent|restrict|volatile)[ \\t]+)*)"
                    + "buffer[ \\t]+(\\w+)",
            Pattern.MULTILINE);
    private static final Pattern UNIFORM_BLOCK = Pattern.compile(
            "^([ \\t]*)(?:layout[ \\t]*\\(([^)]*)\\)[ \\t]*)?uniform[ \\t]+(\\w+)[ \\t]*\\{", Pattern.MULTILINE);
    private static final Pattern UNIFORM = Pattern.compile(
            "^[ \\t]*(?:layout[ \\t]*\\([^)]*\\)[ \\t]*)?(?:(?:readonly|writeonly|coherent|volatile|restrict)[ \\t]+)*"
                    + "uniform[ \\t]+(?:(?:highp|mediump|lowp)[ \\t]+)?(\\w+)[ \\t]+(\\w+)"
                    + "[ \\t]*(?:\\[[ \\t]*(\\w+)[ \\t]*\\])?[ \\t]*;[ \\t]*$",
            Pattern.MULTILINE);
    private static final Pattern IMAGE = Pattern.compile(
            "^([ \\t]*)layout[ \\t]*\\(([^)]*)\\)((?:[ \\t]*(?:readonly|writeonly|coherent|restrict|volatile))*)"
                    + "[ \\t]*uniform((?:[ \\t]+(?:readonly|writeonly|coherent|restrict|volatile|highp|mediump|lowp))*)"
                    + "[ \\t]+([iu]?image\\w+)[ \\t]+(\\w+)[ \\t]*;",
            Pattern.MULTILINE);
    private static final Pattern ANY_UNIFORM = Pattern.compile(
            "^[ \\t]*(?:layout[ \\t]*\\([^)]*\\)[ \\t]*)?(?:\\w+[ \\t]+)*uniform\\b", Pattern.MULTILINE);
    private static final Pattern BINDING = Pattern.compile("binding[ \\t]*=[ \\t]*(\\w+)");
    private static final Pattern SET = Pattern.compile("\\bset[ \\t]*=");

    private ChaosVkGlslTranslator() {
    }

    enum DescriptorKind {
        STORAGE_BUFFER,
        UNIFORM_BUFFER,
        SAMPLED_TEXTURE,
        TEXEL_BUFFER,
        STORAGE_IMAGE
    }

    record Descriptor(DescriptorKind kind, int binding, int slot, String name) {
    }

    record Member(String name, String type, int offset, int arrayLength, int stride) {
    }

    record Translation(String source, List<Descriptor> descriptors, List<Member> members, int uniformBytes) {
    }

    static final class UnsupportedShaderException extends Exception {
        UnsupportedShaderException(String message) {
            super(message);
        }
    }

    static Translation translate(String source) throws UnsupportedShaderException {
        Map<String, Integer> defines = defines(source);
        List<Descriptor> descriptors = new ArrayList<>();
        String rewritten = rewriteStorageBlocks(source, defines, descriptors);
        rewritten = rewriteUniformBlocks(rewritten, defines, descriptors);
        Set<String> images = new HashSet<>();
        rewritten = rewriteImages(rewritten, defines, descriptors, images);

        List<Member> members = new ArrayList<>();
        StringBuilder out = new StringBuilder(rewritten.length() + 256);
        Matcher matcher = UNIFORM.matcher(rewritten);
        int blockInsert = -1;
        int samplers = 0;
        int offset = 0;
        int last = 0;
        int matched = 0;
        while (matcher.find()) {
            matched++;
            String type = matcher.group(1);
            String name = matcher.group(2);
            out.append(rewritten, last, matcher.start());
            last = matcher.end();
            if (images.contains(name)) {
                out.append(matcher.group());
                continue;
            }
            if (type.startsWith("image") || type.startsWith("iimage") || type.startsWith("uimage")) {
                throw new UnsupportedShaderException("image uniform " + name);
            }
            DescriptorKind samplerKind = samplerKind(type);
            if (samplerKind != null) {
                if (matcher.group(3) != null) {
                    throw new UnsupportedShaderException("sampler array " + name);
                }
                int binding = SAMPLER_BASE + samplers++;
                descriptors.add(new Descriptor(samplerKind, binding, -1, name));
                out.append("layout(set = 0, binding = ").append(binding).append(") uniform ").append(type).append(' ')
                        .append(name).append(';');
                continue;
            }
            int size = scalarSize(type);
            int align = scalarAlign(type);
            int arrayLength = matcher.group(3) == null ? 0 : arrayLength(matcher.group(3), defines);
            int stride = 0;
            if (arrayLength > 0 || type.startsWith("mat")) {
                align = 16;
                stride = roundUp(size, 16);
            }
            offset = roundUp(offset, align);
            members.add(new Member(name, type, offset, arrayLength, stride));
            offset += arrayLength > 0 ? stride * arrayLength : size;
            if (blockInsert < 0) {
                blockInsert = out.length();
            }
        }
        out.append(rewritten, last, rewritten.length());
        if (countMatches(ANY_UNIFORM, rewritten) != matched + countMatches(UNIFORM_BLOCK, rewritten)) {
            throw new UnsupportedShaderException("uniform declaration with several names or an unknown form");
        }
        if (blockInsert >= 0) {
            StringBuilder block = new StringBuilder("layout(std140, set = 0, binding = ").append(LOOSE_UNIFORM_BINDING)
                    .append(") uniform ").append(LOOSE_UNIFORM_BLOCK).append(" {\n");
            for (Member member : members) {
                block.append("    ").append(member.type()).append(' ').append(member.name());
                if (member.arrayLength() > 0) {
                    block.append('[').append(member.arrayLength()).append(']');
                }
                block.append(";\n");
            }
            block.append("};\n");
            out.insert(blockInsert, block);
        }
        return new Translation(out.toString(), descriptors, members, roundUp(offset, 16));
    }

    private static String rewriteStorageBlocks(String source, Map<String, Integer> defines,
                                                List<Descriptor> descriptors) throws UnsupportedShaderException {
        Matcher matcher = STORAGE_BLOCK.matcher(source);
        StringBuilder out = new StringBuilder(source.length() + 64);
        int last = 0;
        while (matcher.find()) {
            String qualifiers = matcher.group(2);
            if (SET.matcher(qualifiers).find()) {
                throw new UnsupportedShaderException("explicit descriptor set on " + matcher.group(4));
            }
            int binding = binding(qualifiers, defines, matcher.group(4));
            descriptors.add(new Descriptor(DescriptorKind.STORAGE_BUFFER, binding, binding, matcher.group(4)));
            out.append(source, last, matcher.start())
                    .append(matcher.group(1)).append("layout(set = 0, ").append(qualifiers.trim()).append(')')
                    .append(matcher.group(3)).append("buffer ").append(matcher.group(4));
            last = matcher.end();
        }
        return out.append(source, last, source.length()).toString();
    }

    private static String rewriteUniformBlocks(String source, Map<String, Integer> defines,
                                                List<Descriptor> descriptors) throws UnsupportedShaderException {
        Matcher matcher = UNIFORM_BLOCK.matcher(source);
        StringBuilder out = new StringBuilder(source.length() + 64);
        int last = 0;
        int unbound = 0;
        while (matcher.find()) {
            String qualifiers = matcher.group(2) == null ? "" : matcher.group(2);
            String name = matcher.group(3);
            int glBinding = BINDING.matcher(qualifiers).find() ? binding(qualifiers, defines, name) : -1;
            int binding = UNIFORM_BLOCK_BASE + (glBinding >= 0 ? glBinding : 8 + unbound++);
            descriptors.add(new Descriptor(DescriptorKind.UNIFORM_BUFFER, binding, glBinding, name));
            out.append(source, last, matcher.start())
                    .append(matcher.group(1)).append("layout(std140, set = 0, binding = ").append(binding)
                    .append(") uniform ").append(name).append(" {");
            last = matcher.end();
        }
        return out.append(source, last, source.length()).toString();
    }

    private static String rewriteImages(String source, Map<String, Integer> defines, List<Descriptor> descriptors,
                                        Set<String> images) throws UnsupportedShaderException {
        Matcher matcher = IMAGE.matcher(source);
        StringBuilder out = new StringBuilder(source.length() + 64);
        int last = 0;
        while (matcher.find()) {
            String qualifiers = matcher.group(2);
            String name = matcher.group(6);
            if (SET.matcher(qualifiers).find()) {
                throw new UnsupportedShaderException("explicit descriptor set on " + name);
            }
            int glBinding = binding(qualifiers, defines, name);
            int binding = IMAGE_BASE + glBinding;
            descriptors.add(new Descriptor(DescriptorKind.STORAGE_IMAGE, binding, glBinding, name));
            images.add(name);
            StringBuilder layout = new StringBuilder("layout(set = 0, binding = ").append(binding);
            for (String qualifier : qualifiers.split(",")) {
                if (!qualifier.isBlank() && !BINDING.matcher(qualifier).find()) {
                    layout.append(", ").append(qualifier.trim());
                }
            }
            out.append(source, last, matcher.start()).append(matcher.group(1)).append(layout).append(')')
                    .append(matcher.group(3)).append(matcher.group(4)).append(" uniform ").append(matcher.group(5))
                    .append(' ').append(name).append(';');
            last = matcher.end();
        }
        return out.append(source, last, source.length()).toString();
    }

    private static int binding(String qualifiers, Map<String, Integer> defines, String block)
            throws UnsupportedShaderException {
        Matcher matcher = BINDING.matcher(qualifiers);
        if (!matcher.find()) {
            throw new UnsupportedShaderException("block " + block + " has no binding");
        }
        return constant(matcher.group(1), defines, block);
    }

    private static int arrayLength(String token, Map<String, Integer> defines) throws UnsupportedShaderException {
        int length = constant(token, defines, "array");
        if (length <= 0) {
            throw new UnsupportedShaderException("array length " + token);
        }
        return length;
    }

    private static int constant(String token, Map<String, Integer> defines, String context)
            throws UnsupportedShaderException {
        if (Character.isDigit(token.charAt(0))) {
            return Integer.parseInt(token);
        }
        Integer value = defines.get(token);
        if (value == null) {
            throw new UnsupportedShaderException("unresolved constant " + token + " in " + context);
        }
        return value;
    }

    private static Map<String, Integer> defines(String source) {
        Map<String, Integer> defines = new HashMap<>();
        Matcher matcher = DEFINE.matcher(source);
        while (matcher.find()) {
            defines.put(matcher.group(1), Integer.parseInt(matcher.group(2)));
        }
        return defines;
    }

    private static DescriptorKind samplerKind(String type) {
        if (type.endsWith("samplerBuffer")) {
            return DescriptorKind.TEXEL_BUFFER;
        }
        return type.contains("sampler") ? DescriptorKind.SAMPLED_TEXTURE : null;
    }

    private static int scalarSize(String type) throws UnsupportedShaderException {
        return switch (type) {
            case "int", "uint", "float", "bool" -> 4;
            case "ivec2", "uvec2", "vec2", "bvec2" -> 8;
            case "ivec3", "uvec3", "vec3", "bvec3" -> 12;
            case "ivec4", "uvec4", "vec4", "bvec4" -> 16;
            case "mat2" -> 32;
            case "mat3" -> 48;
            case "mat4" -> 64;
            default -> throw new UnsupportedShaderException("uniform type " + type);
        };
    }

    private static int scalarAlign(String type) {
        return switch (type) {
            case "int", "uint", "float", "bool" -> 4;
            case "ivec2", "uvec2", "vec2", "bvec2" -> 8;
            default -> 16;
        };
    }

    private static int countMatches(Pattern pattern, String source) {
        Matcher matcher = pattern.matcher(source);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private static int roundUp(int value, int alignment) {
        return (value + alignment - 1) / alignment * alignment;
    }
}
