package dev.elifian.chaoslib.common.engine.gpu;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ChaosGpuLayout {
    public static final String GLSL_PREFIX = "CHAOS_";
    public static final String GLSL_GUARD = "CHAOS_GPU_LAYOUT";

    public static final int VEC4_FLOATS = 4;
    public static final int VEC4_BYTES = VEC4_FLOATS * Float.BYTES;
    public static final int MAT4_TEXELS = 4;
    public static final int MAT4_FLOATS = MAT4_TEXELS * VEC4_FLOATS;
    public static final int MAT4_BYTES = MAT4_FLOATS * Float.BYTES;

    public static final int HOST_SAMPLER_COUNT = 12;
    public static final int UNIT_MAIN = 0;
    public static final int UNIT_OVERLAY = 1;
    public static final int UNIT_LIGHTMAP = 2;

    public static final int UNIT_BONE_POSES = 3;
    public static final int UNIT_EMISSIVE_MASK = 4;
    public static final int UNIT_INSTANCE_PACKED_LIGHT = 5;
    public static final int UNIT_INSTANCE_EMISSIVE_STRENGTH = 6;
    public static final int UNIT_INSTANCE_POSE_BASE = 7;
    public static final int UNIT_INSTANCE_EMISSIVE_BASE = 8;
    public static final int UNIT_BONE_LIGHT = 9;
    public static final int UNIT_INSTANCE_LIGHT_BASE = 10;
    public static final int UNIT_BLOCK_LIGHT_VOLUME = 11;
    public static final int UNIT_SKY_LIGHT_VOLUME = 12;
    public static final int UNIT_COLOR_LIGHT_VOLUME = 13;
    public static final int UNIT_INSTANCE_MATRIX = 13;
    public static final int UNIT_INSTANCE_COLOR = 14;
    public static final int UNIT_LOCATORS = 7;

    public static final int UNIT_BONE_RESOLVE_LOCAL_POSE = 5;
    public static final int UNIT_BONE_RESOLVE_PREVIOUS = 6;
    public static final int UNIT_LOCATOR_DEFINITIONS = 8;

    public static final int UNIT_ANIMATION_TRANSITION_POSE = 8;
    public static final int UNIT_ANIMATION_CLIPS = 9;
    public static final int UNIT_ANIMATION_CHANNELS = 10;
    public static final int UNIT_ANIMATION_KEYFRAMES = 11;
    public static final int UNIT_ANIMATION_BONE_DEFINITIONS = 12;
    public static final int UNIT_ANIMATION_ACTIVE_STATE = 13;
    public static final int UNIT_ANIMATION_RUNTIME_CHANNELS = 14;
    public static final int UNIT_ANIMATION_CONTROLLER_STATE = 15;

    public static final int UNIT_ENGINE_EFFECT_MASK = 3;
    public static final int UNIT_ENGINE_HIZ = 14;

    public static final int UNIT_PACK_ENGINE_VERTEX_DATA = 20;
    public static final int UNIT_PACK_ENGINE_INSTANCES_INT = 21;
    public static final int UNIT_PACK_ENGINE_INSTANCES_FLOAT = 22;
    public static final int UNIT_PACK_ENGINE_POSES = 23;
    public static final int UNIT_PACK_ENGINE_VISIBLE = 24;
    public static final int UNIT_PACK_ENGINE_SPACES = 25;

    public static final int UNIT_PACK_SKINNED_BONE_POSE = 20;
    public static final int UNIT_PACK_SKINNED_BONE_INDEX = 21;
    public static final int UNIT_PACK_SKINNED_BONE_LIGHT = 22;
    public static final int UNIT_PACK_SKINNED_BLOCK_LIGHT_VOLUME = 23;
    public static final int UNIT_PACK_SKINNED_SKY_LIGHT_VOLUME = 24;
    public static final int UNIT_PACK_SKINNED_INSTANCE_MATRIX = 25;
    public static final int UNIT_PACK_SKINNED_INSTANCE_POSE_BASE = 26;
    public static final int UNIT_PACK_SKINNED_INSTANCE_PACKED_LIGHT = 27;
    public static final int UNIT_PACK_SKINNED_INSTANCE_LIGHT_BASE = 28;

    public static final int UNIT_PACK_EFFECT_INSTANCES_FROM_TOP = 1;
    public static final int UNIT_PACK_EFFECT_MASK_FROM_TOP = 2;

    public static final int BINDING_ENGINE_INSTANCES = 0;
    public static final int BINDING_ENGINE_COMMANDS = 1;
    public static final int BINDING_ENGINE_VISIBLE = 2;
    public static final int BINDING_ENGINE_HISTORY = 3;
    public static final int BINDING_ENGINE_POSES = 4;
    public static final int BINDING_ENGINE_HIDDEN_SECTIONS = 5;
    public static final int BINDING_ENGINE_SPACES = 6;

    public static final int BINDING_ANIMATION_SAMPLED_POSES = 0;
    public static final int BINDING_ANIMATION_POSE_REQUESTS = 1;
    public static final int BINDING_BONE_RESOLVED = 0;
    public static final int BINDING_LOCATOR_RESOLVED = 0;
    public static final int BINDING_LIGHT_VOLUME_COLOR = 0;
    public static final int BINDING_LIGHT_VOLUME_CHANGES = 1;
    public static final int BINDING_LIGHT_VOLUME_MEDIUM = 2;
    public static final int BINDING_LIGHT_VOLUME_LEVELS = 3;
    public static final int BINDING_LIGHT_VOLUME_PAGES = 4;
    public static final int BINDING_LIGHT_VOLUME_REGION = 5;

    public static final int IMAGE_HIZ_SOURCE = 0;
    public static final int IMAGE_HIZ_TARGET = 1;

    public static final int FEEDBACK_OUTPUT = 0;

    public static final int ATTRIBUTE_POSITION = 0;
    public static final int ATTRIBUTE_COLOR = 1;
    public static final int ATTRIBUTE_UV0 = 2;
    public static final int ATTRIBUTE_BONE_INDEX = 3;
    public static final int ATTRIBUTE_NORMAL = 4;
    public static final int ATTRIBUTE_MID_TEX_COORD = 5;
    public static final int ATTRIBUTE_TANGENT = 6;
    public static final int ATTRIBUTE_INSTANCE_ID = 7;

    public static final int ATTRIBUTE_PACK_POSITION = 0;
    public static final int ATTRIBUTE_PACK_COLOR = 1;
    public static final int ATTRIBUTE_PACK_UV0 = 2;
    public static final int ATTRIBUTE_PACK_OVERLAY = 3;
    public static final int ATTRIBUTE_PACK_LIGHTMAP = 4;
    public static final int ATTRIBUTE_PACK_NORMAL = 5;
    public static final int ATTRIBUTE_PACK_ENTITY_ID = 11;
    public static final int ATTRIBUTE_PACK_MID_TEX_COORD = 12;
    public static final int ATTRIBUTE_PACK_TANGENT = 13;

    public static final int ATTRIBUTE_PREPASS_BONE_INDEX = 0;
    public static final int ATTRIBUTE_PREPASS_BONE_DEPTH = 1;

    public static final int MESH_VERTEX_POSITION_OFFSET = 0;
    public static final int MESH_VERTEX_COLOR_OFFSET = MESH_VERTEX_POSITION_OFFSET + 3 * Float.BYTES;
    public static final int MESH_VERTEX_UV0_OFFSET = MESH_VERTEX_COLOR_OFFSET + Integer.BYTES;
    public static final int MESH_VERTEX_BONE_INDEX_OFFSET = MESH_VERTEX_UV0_OFFSET + 2 * Float.BYTES;
    public static final int MESH_VERTEX_NORMAL_OFFSET = MESH_VERTEX_BONE_INDEX_OFFSET + Integer.BYTES;
    public static final int MESH_VERTEX_MID_TEX_COORD_OFFSET = MESH_VERTEX_NORMAL_OFFSET + Integer.BYTES;
    public static final int MESH_VERTEX_TANGENT_OFFSET = MESH_VERTEX_MID_TEX_COORD_OFFSET + 2 * Float.BYTES;
    public static final int MESH_VERTEX_STRIDE = MESH_VERTEX_TANGENT_OFFSET + Integer.BYTES;

    public static final int TRANSFORMED_VERTEX_POSITION_OFFSET = 0;
    public static final int TRANSFORMED_VERTEX_UV2_OFFSET = TRANSFORMED_VERTEX_POSITION_OFFSET + 3 * Float.BYTES;
    public static final int TRANSFORMED_VERTEX_NORMAL_OFFSET = TRANSFORMED_VERTEX_UV2_OFFSET + Integer.BYTES;
    public static final int TRANSFORMED_VERTEX_TANGENT_OFFSET = TRANSFORMED_VERTEX_NORMAL_OFFSET + Integer.BYTES;
    public static final int TRANSFORMED_VERTEX_STRIDE = TRANSFORMED_VERTEX_TANGENT_OFFSET + Integer.BYTES;

    public static final int MESH_LOD_LEVELS = 4;
    public static final int MESH_FACE_GROUPS = 8;
    public static final int MESH_ALWAYS_GROUP = 6;
    public static final int MESH_ALL_GROUP = 7;
    public static final int MESH_LANES = MESH_LOD_LEVELS * MESH_FACE_GROUPS;

    public static final int INDIRECT_COMMAND_INTS = 5;
    public static final int INDIRECT_COMMAND_BYTES = INDIRECT_COMMAND_INTS * Integer.BYTES;
    public static final int LOD_ENTRY_FLOATS = 3;
    public static final int LOD_ENTRY_BYTES = LOD_ENTRY_FLOATS * Float.BYTES;

    public static final int BLOCK_TEXEL_BLOCK_POS = 0;
    public static final int BLOCK_TEXEL_OFFSET_RADIUS = 1;
    public static final int BLOCK_TEXEL_POSE = 2;
    public static final int BLOCK_TEXEL_MISC = 3;
    public static final int BLOCK_TEXEL_FACE_LIGHT = 4;
    public static final int BLOCK_TEXEL_EFFECT_PARAMS = 5;
    public static final int BLOCK_YAW_SHIFT = 1;
    public static final int BLOCK_YAW_MASK = 3;
    public static final int BLOCK_FACE_MASK_SHIFT = 3;
    public static final int BLOCK_FACE_MASK = 0x3F;
    public static final int BLOCK_RECORD_TEXELS = 6;
    public static final int BLOCK_RECORD_BYTES = BLOCK_RECORD_TEXELS * VEC4_BYTES;
    public static final int BLOCK_FLAG_ACTIVE = 1;
    public static final int BLOCK_FLAG_ANIM_TRIGGERED = 1 << 9;
    public static final int BLOCK_TARGET_SHIFT = 16;
    public static final int BLOCK_SPACE_SHIFT = 16;
    public static final int SPACE_RECORD_TEXELS = 4;

    public static final int ENTITY_TEXEL_PREV_BLOCK = 0;
    public static final int ENTITY_TEXEL_PREV_OFFSET = 1;
    public static final int ENTITY_TEXEL_CURR_BLOCK = 2;
    public static final int ENTITY_TEXEL_CURR_OFFSET = 3;
    public static final int ENTITY_TEXEL_POSE = 4;
    public static final int ENTITY_TEXEL_MISC = 5;
    public static final int ENTITY_TEXEL_PITCH = 6;
    public static final int ENTITY_TEXEL_EFFECTS = 7;
    public static final int ENTITY_TEXEL_EFFECT_PARAMS = 8;
    public static final int ENTITY_RECORD_TEXELS = 9;
    public static final int ENTITY_RECORD_BYTES = ENTITY_RECORD_TEXELS * VEC4_BYTES;
    public static final int ENTITY_FLAG_ACTIVE = 1;

    public static final int EFFECT_RECORD_TEXELS = 8;
    public static final int EFFECT_RECORD_BYTES = EFFECT_RECORD_TEXELS * VEC4_BYTES;

    public static final int ANIMATION_CLIP_TEXELS = 1;
    public static final int ANIMATION_CHANNEL_TEXELS = 3;
    public static final int ANIMATION_KEYFRAME_TEXELS = 5;
    public static final int ANIMATION_CLIP_FLOATS = ANIMATION_CLIP_TEXELS * VEC4_FLOATS;
    public static final int ANIMATION_CHANNEL_FLOATS = ANIMATION_CHANNEL_TEXELS * VEC4_FLOATS;
    public static final int ANIMATION_KEYFRAME_FLOATS = ANIMATION_KEYFRAME_TEXELS * VEC4_FLOATS;
    public static final int ANIMATION_BONE_DEFINITION_TEXELS = 4;
    public static final int ANIMATION_TRANSITION_POSE_TEXELS = 3;
    public static final int LOCATOR_DEFINITION_TEXELS = 2;

    public static final int WORKGROUP_ENGINE_CULL = 64;
    public static final int WORKGROUP_ANIMATION = 64;
    public static final int WORKGROUP_BONE_RESOLVE = 64;
    public static final int WORKGROUP_LOCATOR_RESOLVE = 64;
    public static final int WORKGROUP_HIZ = 8;
    public static final int WORKGROUP_LIGHT_VOLUME = 64;
    public static final int LIGHT_VOLUME_SECTION_VOXELS = 16 * 16 * 16;

    private static final Map<String, Integer> CONSTANTS = collect();
    private static final String DEFINES = render(CONSTANTS);
    private static final Pattern NAME = Pattern.compile("\\b" + GLSL_PREFIX + "[A-Z0-9_]+\\b");

    private ChaosGpuLayout() {
    }

    public static Map<String, Integer> constants() {
        return CONSTANTS;
    }

    public static String defines() {
        return DEFINES;
    }

    public static void main(String[] arguments) throws IOException {
        Path output = Path.of(arguments[0]);
        Files.createDirectories(output.getParent());
        Files.writeString(output, DEFINES);
    }

    public static String inject(String source) {
        int version = versionDirective(source);
        if (version < 0) {
            return DEFINES + source;
        }
        int lineEnd = source.indexOf('\n', version);
        if (lineEnd < 0) {
            return source + '\n' + DEFINES;
        }
        return source.substring(0, lineEnd + 1) + DEFINES + source.substring(lineEnd + 1);
    }

    public static String resolve(String source) {
        Matcher matcher = NAME.matcher(source);
        StringBuilder builder = new StringBuilder(source.length());
        while (matcher.find()) {
            Integer value = CONSTANTS.get(matcher.group());
            if (value == null) {
                throw new IllegalArgumentException("Unknown GPU layout constant " + matcher.group());
            }
            matcher.appendReplacement(builder, value.toString());
        }
        matcher.appendTail(builder);
        return builder.toString();
    }

    private static int versionDirective(String source) {
        int cursor = 0;
        while (cursor < source.length()) {
            char current = source.charAt(cursor);
            if (Character.isWhitespace(current)) {
                cursor++;
            } else if (source.startsWith("//", cursor)) {
                int end = source.indexOf('\n', cursor + 2);
                cursor = end < 0 ? source.length() : end + 1;
            } else if (source.startsWith("/*", cursor)) {
                int end = source.indexOf("*/", cursor + 2);
                cursor = end < 0 ? source.length() : end + 2;
            } else {
                return source.startsWith("#version", cursor) ? cursor : -1;
            }
        }
        return -1;
    }

    private static Map<String, Integer> collect() {
        Map<String, Integer> constants = new TreeMap<>();
        for (Field field : ChaosGpuLayout.class.getDeclaredFields()) {
            int modifiers = field.getModifiers();
            if (field.getType() != int.class || !Modifier.isPublic(modifiers) || !Modifier.isStatic(modifiers)
                    || !Modifier.isFinal(modifiers)) {
                continue;
            }
            try {
                constants.put(GLSL_PREFIX + field.getName(), field.getInt(null));
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException(exception);
            }
        }
        return Map.copyOf(constants);
    }

    private static String render(Map<String, Integer> constants) {
        StringBuilder builder = new StringBuilder(64 + constants.size() * 48);
        builder.append("#ifndef ").append(GLSL_GUARD).append('\n');
        builder.append("#define ").append(GLSL_GUARD).append('\n');
        new TreeMap<>(constants).forEach((name, value) ->
                builder.append("#define ").append(name).append(' ').append(value).append('\n'));
        builder.append("#endif\n");
        return builder.toString();
    }
}
