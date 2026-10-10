package dev.elifian.chaoslib.common.compat.sodium;

import com.mojang.logging.LogUtils;
import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuShaderSources;
import org.slf4j.Logger;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ChaosSodiumTerrainColorInjector {
    private static final String VERTEX_ANCHOR = "vec3 position = _vert_position + translation;";
    private static final String VERTEX_INJECTION = VERTEX_ANCHOR
            + "\n    chaos_WorldPos = position;"
            + "\n    chaos_SkyColor = texture(u_LightTex, vec2(0.0625, _vert_tex_light_coord.y)).rgb;"
            + "\n    chaos_AmbientColor = _vert_color.rgb;";
    private static final String VERTEX_DECLARATION_ANCHOR = "uniform sampler2D u_LightTex;";
    private static final String VERTEX_DECLARATION = VERTEX_DECLARATION_ANCHOR
            + "\n\nout vec3 chaos_WorldPos;\nout vec3 chaos_SkyColor;\nout vec3 chaos_AmbientColor;";

    private static final String FRAGMENT_DECLARATION_ANCHOR = "uniform sampler2D u_BlockTex;";
    private static final String COLORED_LIGHT_SOURCE = "assets/minecraft/shaders/include/chaos_colored_light.glsl";
    private static final String FRAGMENT_DECLARATION = FRAGMENT_DECLARATION_ANCHOR + "\n\n"
            + "in vec3 chaos_WorldPos;\n"
            + "in vec3 chaos_SkyColor;\n"
            + "in vec3 chaos_AmbientColor;\n"
            + "uniform vec3 chaos_CameraWorldPos;\n"
            + "uniform vec3 chaos_ColorVolumeOrigin;\n"
            + "uniform vec3 chaos_ColorVolumeSize;\n"
            + "uniform samplerBuffer chaos_ColorVolumeSampler;\n\n"
            + "vec4 chaos_colorAt(ivec3 voxel) {\n"
            + "    ivec3 size = ivec3(chaos_ColorVolumeSize);\n"
            + "    if (any(lessThan(voxel, ivec3(0))) || any(greaterThanEqual(voxel, size))) {\n"
            + "        return vec4(0.0);\n"
            + "    }\n"
            + "    ivec3 world = voxel + ivec3(chaos_ColorVolumeOrigin);\n"
            + "    ivec3 sections = size >> 4;\n"
            + "    ivec3 ring = ((world >> 4) + sections * 262144) % sections;\n"
            + "    ivec3 inner = world & 15;\n"
            + "    int index = ((ring.y + sections.y * (ring.x + sections.x * ring.z)) << 12) | inner.x | (inner.z << 4) | (inner.y << 8);\n"
            + "    return texelFetch(chaos_ColorVolumeSampler, index);\n"
            + "}\n\n"
            + "vec4 chaos_sampleColorLight() {\n"
            + "    vec3 facePos = chaos_WorldPos + chaos_CameraWorldPos;\n"
            + "    vec3 faceNormal = cross(dFdx(chaos_WorldPos), dFdy(chaos_WorldPos));\n"
            + "    float normalLength = length(faceNormal);\n"
            + "    if (normalLength > 0.0) {\n"
            + "        faceNormal /= normalLength;\n"
            + "        faceNormal *= dot(faceNormal, chaos_CameraWorldPos - facePos) < 0.0 ? -1.0 : 1.0;\n"
            + "    }\n"
            + "    vec3 local = facePos + faceNormal * 0.501 - chaos_ColorVolumeOrigin - vec3(0.5);\n"
            + "    ivec3 base = ivec3(floor(local));\n"
            + "    vec3 weight = fract(local);\n"
            + "    vec4 lower = mix(chaos_colorAt(base), chaos_colorAt(base + ivec3(1, 0, 0)), weight.x);\n"
            + "    vec4 upper = mix(chaos_colorAt(base + ivec3(0, 1, 0)), chaos_colorAt(base + ivec3(1, 1, 0)), weight.x);\n"
            + "    vec4 nearColor = mix(lower, upper, weight.y);\n"
            + "    lower = mix(chaos_colorAt(base + ivec3(0, 0, 1)), chaos_colorAt(base + ivec3(1, 0, 1)), weight.x);\n"
            + "    upper = mix(chaos_colorAt(base + ivec3(0, 1, 1)), chaos_colorAt(base + ivec3(1, 1, 1)), weight.x);\n"
            + "    return mix(nearColor, mix(lower, upper, weight.y), weight.z);\n"
            + "}";

    private static final String FRAGMENT_TINT_ANCHOR = "color *= v_Color; // Apply per-vertex color modulator";
    private static final String FRAGMENT_TINT_INJECTION =
            "    vec4 levels = chaos_sampleColorLight();\n"
            + "    vec3 lit = levels.a > 0.0\n"
            + "            ? chaos_coloredLight(v_Color.rgb, chaos_AmbientColor * chaos_SkyColor, chaos_AmbientColor, levels)\n"
            + "            : v_Color.rgb;\n"
            + "    if (levels.a > 0.0) {\n"
            + "        color.rgb = chaos_coloredSurface(color.rgb, levels, chaos_coloredSurfaceTint);\n"
            + "    }\n"
            + "    color.rgb *= lit;\n"
            + "    color.a *= v_Color.a;";
    private static final String LEGACY_FRAGMENT_TINT_ANCHOR = "diffuseColor.rgb *= v_Color.rgb;";
    private static final String LEGACY_FRAGMENT_TINT_INJECTION =
            "    vec4 levels = chaos_sampleColorLight();\n"
            + "    vec3 lit = levels.a > 0.0\n"
            + "            ? chaos_coloredLight(v_Color.rgb, chaos_AmbientColor * chaos_SkyColor, chaos_AmbientColor, levels)\n"
            + "            : v_Color.rgb;\n"
            + "    if (levels.a > 0.0) {\n"
            + "        diffuseColor.rgb = chaos_coloredSurface(diffuseColor.rgb, levels, chaos_coloredSurfaceTint);\n"
            + "    }\n"
            + "    diffuseColor.rgb *= lit;";

    private ChaosSodiumTerrainColorInjector() {
    }

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    public static String injectVertex(String source) {
        if (!source.contains(VERTEX_DECLARATION_ANCHOR) || !source.contains(VERTEX_ANCHOR)) {
            warnSkipped("vertex");
            return source;
        }

        String withDeclaration = source.replace(VERTEX_DECLARATION_ANCHOR, VERTEX_DECLARATION);
        return withDeclaration.replace(VERTEX_ANCHOR, VERTEX_INJECTION);
    }

    public static String injectFragment(String source) {
        if (!source.contains(FRAGMENT_DECLARATION_ANCHOR) || !source.contains(FRAGMENT_TINT_ANCHOR)) {
            warnSkipped("fragment");
            return source;
        }

        String withDeclaration = source.replace(FRAGMENT_DECLARATION_ANCHOR, fragmentDeclaration());
        return withDeclaration.replace(FRAGMENT_TINT_ANCHOR, FRAGMENT_TINT_INJECTION);
    }

    public static String injectFragmentLegacy(String source) {
        if (!source.contains(FRAGMENT_DECLARATION_ANCHOR) || !source.contains(LEGACY_FRAGMENT_TINT_ANCHOR)) {
            warnSkipped("legacy fragment");
            return source;
        }

        String withDeclaration = source.replace(FRAGMENT_DECLARATION_ANCHOR, fragmentDeclaration());
        return withDeclaration.replace(LEGACY_FRAGMENT_TINT_ANCHOR, LEGACY_FRAGMENT_TINT_INJECTION);
    }

    private static String fragmentDeclaration() {
        return FRAGMENT_DECLARATION + "\n\n" + ChaosGpuShaderSources.loadResolved(COLORED_LIGHT_SOURCE);
    }

    private static void warnSkipped(String stage) {
        if (WARNED.add(stage)) {
            LOGGER.warn("Sodium terrain {} shader layout not recognised; coloured light is disabled for terrain", stage);
        }
    }
}
