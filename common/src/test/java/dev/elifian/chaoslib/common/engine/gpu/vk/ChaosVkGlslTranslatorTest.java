package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkGlslTranslator.Descriptor;
import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkGlslTranslator.DescriptorKind;
import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkGlslTranslator.Member;
import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkGlslTranslator.Translation;
import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkGlslTranslator.UnsupportedShaderException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class ChaosVkGlslTranslatorTest {
    @Test
    void looseOffsets() throws UnsupportedShaderException {
        Translation translation = ChaosVkGlslTranslator.translate("#version 430 core\n#define PLANES 2\nuniform int Count;\nuniform ivec3 Block;\nuniform vec3 Frac;\nuniform float Distance;\nuniform vec4 Planes[PLANES];\nuniform vec2 Scale;\nuniform mat4 ViewProj;\nvoid main() {}\n");
        Map<String, Integer> offsets = translation.members().stream().collect(Collectors.toMap(Member::name, Member::offset));

        assertEquals(Map.of("Count", 0, "Block", 16, "Frac", 32, "Distance", 44, "Planes", 48, "Scale", 80, "ViewProj", 96), offsets);
        assertEquals(160, translation.uniformBytes());
    }

    @Test
    void looseBlock() throws UnsupportedShaderException {
        Translation translation = ChaosVkGlslTranslator.translate("#version 430 core\nuniform float Time;\nuniform vec2 Size;\nvoid main() {}\n");

        assertEquals("#version 430 core\nlayout(std140, set = 0, binding = 63) uniform ChaosVkUniforms {\n    float Time;\n    vec2 Size;\n};\n\n\nvoid main() {}\n", translation.source());
        assertEquals(List.of(new Member("Time", "float", 0, 0, 0), new Member("Size", "vec2", 8, 0, 0)), translation.members());
        assertEquals(16, translation.uniformBytes());
    }

    @Test
    void arrayStride() throws UnsupportedShaderException {
        Translation translation = ChaosVkGlslTranslator.translate("uniform float Weights[3];\nuniform float Tail;\n");

        assertEquals(List.of(new Member("Weights", "float", 0, 3, 16), new Member("Tail", "float", 48, 0, 0)), translation.members());
        assertEquals(64, translation.uniformBytes());
    }

    @Test
    void samplerBindings() throws UnsupportedShaderException {
        Translation translation = ChaosVkGlslTranslator.translate("uniform sampler2D Depth;\nuniform isamplerBuffer Ids;\n");

        assertEquals("layout(set = 0, binding = 48) uniform sampler2D Depth;\nlayout(set = 0, binding = 49) uniform isamplerBuffer Ids;\n", translation.source());
        assertEquals(List.of(new Descriptor(DescriptorKind.SAMPLED_TEXTURE, 48, -1, "Depth"), new Descriptor(DescriptorKind.TEXEL_BUFFER, 49, -1, "Ids")), translation.descriptors());
        assertEquals(0, translation.uniformBytes());
    }

    @Test
    void storageBlock() throws UnsupportedShaderException {
        Translation translation = ChaosVkGlslTranslator.translate("#define DATA 3\nlayout(std430, binding = DATA) readonly buffer Data { uint values[]; };\n");

        assertEquals("#define DATA 3\nlayout(set = 0, std430, binding = DATA) readonly buffer Data { uint values[]; };\n", translation.source());
        assertEquals(List.of(new Descriptor(DescriptorKind.STORAGE_BUFFER, 3, 3, "Data")), translation.descriptors());
    }

    @Test
    void uniformBlock() throws UnsupportedShaderException {
        Translation translation = ChaosVkGlslTranslator.translate("layout(std140, binding = 1) uniform Frame { vec4 time; };\nuniform Extra { vec4 value; };\n");

        assertEquals("layout(std140, set = 0, binding = 33) uniform Frame { vec4 time; };\nlayout(std140, set = 0, binding = 40) uniform Extra { vec4 value; };\n", translation.source());
        assertEquals(List.of(new Descriptor(DescriptorKind.UNIFORM_BUFFER, 33, 1, "Frame"), new Descriptor(DescriptorKind.UNIFORM_BUFFER, 40, -1, "Extra")), translation.descriptors());
    }

    @Test
    void storageImage() throws UnsupportedShaderException {
        Translation translation = ChaosVkGlslTranslator.translate("layout(r32ui, binding = 2) writeonly uniform uimage2D Target;\n");

        assertEquals("layout(set = 0, binding = 66, r32ui) writeonly uniform uimage2D Target;\n", translation.source());
        assertEquals(List.of(new Descriptor(DescriptorKind.STORAGE_IMAGE, 66, 2, "Target")), translation.descriptors());
    }

    @Test
    void rejectsLooseImage() {
        assertThrows(UnsupportedShaderException.class, () -> ChaosVkGlslTranslator.translate("#version 430 core\nlayout(r32f) uniform image2D Target;\nvoid main() {}\n"));
    }

    @Test
    void rejectsSharedDeclaration() {
        assertThrows(UnsupportedShaderException.class, () -> ChaosVkGlslTranslator.translate("#version 430 core\nuniform int First, Second;\nvoid main() {}\n"));
    }

    @Test
    void rejectsUnboundBuffer() {
        assertThrows(UnsupportedShaderException.class, () -> ChaosVkGlslTranslator.translate("#version 430 core\nlayout(std430) buffer Unbound { uint values[]; };\nvoid main() {}\n"));
    }

    @Test
    void rejectsUnknownArrayLength() {
        assertThrows(UnsupportedShaderException.class, () -> ChaosVkGlslTranslator.translate("uniform vec4 Planes[COUNT];\n"));
    }
}
