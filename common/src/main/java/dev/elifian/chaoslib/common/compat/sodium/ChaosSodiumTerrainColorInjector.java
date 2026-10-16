package dev.elifian.chaoslib.common.compat.sodium;

import com.mojang.logging.LogUtils;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSources;
import org.slf4j.Logger;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ChaosSodiumTerrainColorInjector {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final String SHADER_FOLDER = "assets/chaoslib/shaders/internal/sodium/";
    private static final String VERTEX_DECLARATION_ANCHOR = "uniform sampler2D u_LightTex;";
    private static final String VERTEX_ANCHOR = "vec3 position = _vert_position + translation;";
    private static final String FRAGMENT_DECLARATION_ANCHOR = "uniform sampler2D u_BlockTex;";
    private static final String FRAGMENT_TINT_ANCHOR = "color *= v_Color; // Apply per-vertex color modulator";
    private static final String LEGACY_FRAGMENT_TINT_ANCHOR = "diffuseColor.rgb *= v_Color.rgb;";

    private ChaosSodiumTerrainColorInjector() {
    }

    public static String injectVertex(String source) {
        if (!source.contains(VERTEX_DECLARATION_ANCHOR) || !source.contains(VERTEX_ANCHOR)) {
            warnSkipped("vertex");
            return source;
        }
        return source
                .replace(VERTEX_DECLARATION_ANCHOR, VERTEX_DECLARATION_ANCHOR + "\n"
                        + load("terrain_vertex_declarations.glsl"))
                .replace(VERTEX_ANCHOR, VERTEX_ANCHOR + "\n" + load("terrain_vertex.glsl"));
    }

    public static String injectFragment(String source) {
        boolean isLegacy = !source.contains(FRAGMENT_TINT_ANCHOR);
        String tintAnchor = isLegacy ? LEGACY_FRAGMENT_TINT_ANCHOR : FRAGMENT_TINT_ANCHOR;
        if (!source.contains(FRAGMENT_DECLARATION_ANCHOR) || !source.contains(tintAnchor)) {
            warnSkipped("fragment");
            return source;
        }
        return source
                .replace(FRAGMENT_DECLARATION_ANCHOR,
                        FRAGMENT_DECLARATION_ANCHOR + "\n" + load("terrain_fragment_declarations.glsl"))
                .replace(tintAnchor, load(isLegacy ? "terrain_fragment_tint_legacy.glsl"
                        : "terrain_fragment_tint.glsl"));
    }

    private static String load(String fileName) {
        return ChaosGpuShaderSources.loadResolved(SHADER_FOLDER + fileName);
    }

    private static void warnSkipped(String stage) {
        if (WARNED.add(stage)) {
            LOGGER.warn("Sodium terrain {} shader layout not recognised; coloured light is disabled for terrain",
                    stage);
        }
    }
}
