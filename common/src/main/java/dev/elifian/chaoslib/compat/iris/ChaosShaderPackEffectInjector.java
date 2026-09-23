package dev.elifian.chaoslib.compat.iris;

import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.gpu.shader.ChaosGpuShaderSources;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Weaves a {@link ChaosShaderEffect} into a shader pack's own entity program, so an effect draws the same
 * with a pack as through the engine's core program.
 *
 * <p>The caller submits model-space vertices (the posed model before the entity's own rotation and
 * placement) and supplies that transform as {@code chaos_EffectModelMat}. The vertex stage's attribute
 * reads are rewritten to go through the effect's vertex hook first and the transform second, so the pack
 * sees ordinary posed vertices. The pack's fragment {@code main} is renamed and wrapped: after it runs,
 * the effect's fragment hook edits the pack's first colour output (albedo in deferred packs), with the
 * effected UV and a world-oriented normal carried across by two extra varyings. {@code bone} comes from
 * the {@code chaos_EffectBone} uniform and {@code mask} from {@code chaos_EffectMask}. The pack lights the
 * ordinary program itself, so {@code emissive} is honoured by a second, glow variant woven into the pack's
 * glowing-entity program, which keeps only emissive pixels.
 */
public final class ChaosShaderPackEffectInjector {
    private static final String EFFECT_API_PATH = "assets/chaoslib/shaders/internal/engine/effect_api.glsl";
    private static final String VERTEX_HOOK_STUB =
            "void chaosEffectVertex(inout ChaosEffectVertex v, vec4 params, float time) {}\n";
    private static final String FRAGMENT_HOOK_STUB =
            "void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time) {}\n";

    private static final Pattern DIRECTIVE_PREFIX = Pattern.compile(
            "(?s)\\A(\\s*(?:#version[^\\n]*\\n|#extension[^\\n]*\\n|//[^\\n]*\\n|/\\*.*?\\*/|\\s)*)");
    private static final Pattern VERSION = Pattern.compile("#version\\s+(\\d+)");
    private static final Pattern FTRANSFORM_CALL = Pattern.compile("\\bftransform\\s*\\(\\s*\\)");
    private static final Pattern MAIN = Pattern.compile("\\bvoid\\s+main\\s*\\(\\s*(?:void)?\\s*\\)");
    private static final Pattern LOCATION_ZERO_OUTPUT = Pattern.compile(
            "layout\\s*\\(\\s*location\\s*=\\s*0\\s*\\)\\s*out\\s+vec4\\s+(\\w+)\\s*;");
    private static final Pattern FIRST_OUTPUT = Pattern.compile("(?m)^\\s*out\\s+vec4\\s+(\\w+)\\s*;");

    private static @Nullable String effectApi;

    private ChaosShaderPackEffectInjector() {
    }

    /** @return the rewritten vertex stage, or {@code null} when it cannot host the effect */
    public static @Nullable String injectVertex(@Nullable String source, ChaosShaderEffect effect) {
        if (source == null || source.isBlank() || source.contains("chaos_EffectModelMat")) {
            return null;
        }
        Names names = containsIdentifier(source, "vaPosition") ? Names.CORE : Names.COMPATIBILITY;
        if (names == Names.COMPATIBILITY
                && !containsIdentifier(source, "gl_Vertex")
                && !FTRANSFORM_CALL.matcher(source).find()) {
            return null;
        }
        boolean modern = isModern(source);

        StringBuilder declarations = new StringBuilder(effectApi())
                .append(effect.vertexSource() == null ? VERTEX_HOOK_STUB : effect.vertexSource() + "\n")
                .append("uniform mat4 chaos_EffectModelMat;\n")
                .append("uniform mat3 chaos_EffectNormalMat;\n")
                .append("uniform vec4 chaos_EffectParams;\n")
                .append("uniform float chaos_EffectTime;\n")
                .append("uniform int chaos_EffectBone;\n")
                .append(modern ? "out" : "varying").append(" vec2 chaos_effectUv;\n")
                .append(modern ? "out" : "varying").append(" vec3 chaos_effectNormal;\n")
                .append("ChaosEffectVertex chaos_effectVertex;\n")
                .append("bool chaos_effectResolved = false;\n")
                .append("vec4 chaos_effectPosition();\n")
                .append("vec3 chaos_effectNormalOut();\n")
                .append("vec2 chaos_effectUvOut();\n")
                .append("vec4 chaos_effectColorOut();\n")
                .append("vec3 chaos_effectTangentAxis(vec3 axis);\n");
        if (names == Names.CORE) {
            // The resolver reads every attribute; declare the ones this pack never mentions itself.
            declareIfMissing(declarations, source, "vaNormal", "vec3", modern);
            declareIfMissing(declarations, source, "vaUV0", "vec2", modern);
            declareIfMissing(declarations, source, "vaColor", "vec4", modern);
        }

        String rewritten = FTRANSFORM_CALL.matcher(source).replaceAll("CHAOS_FTRANSFORM_PLACEHOLDER");
        String position = "chaos_effectPosition()";
        String normal = "chaos_effectNormalOut()";
        String color = "chaos_effectColorOut()";
        if (names == Names.CORE) {
            rewritten = replaceIdentifier(rewritten, "vaPosition", position + ".xyz");
            rewritten = replaceIdentifier(rewritten, "vaNormal", normal);
            rewritten = replaceIdentifier(rewritten, "vaUV0", "chaos_effectUvOut()");
            rewritten = replaceIdentifier(rewritten, "vaColor", color);
        } else {
            rewritten = replaceIdentifier(rewritten, "gl_Vertex", position);
            rewritten = replaceIdentifier(rewritten, "gl_Normal", normal);
            rewritten = replaceIdentifier(rewritten, "gl_MultiTexCoord0",
                    "vec4(chaos_effectUvOut(), 0.0, 1.0)");
            rewritten = replaceIdentifier(rewritten, "gl_Color", color);
        }
        rewritten = replaceIdentifier(rewritten, "at_tangent",
                "vec4(chaos_effectTangentAxis(at_tangent.xyz), at_tangent.w)");
        rewritten = rewritten.replace("CHAOS_FTRANSFORM_PLACEHOLDER", "(gl_ModelViewProjectionMatrix * " + position + ")");

        // Defined last so it sees every attribute the pack declares.
        String resolver = "\nvoid chaos_effectResolve() {\n"
                + "    if (chaos_effectResolved) {\n        return;\n    }\n"
                + "    chaos_effectResolved = true;\n"
                + "    chaos_effectVertex = ChaosEffectVertex(" + names.rawPosition + ", " + names.rawNormal + ", "
                + names.rawUv + ", " + names.rawColor + ", chaos_EffectBone);\n"
                + "    chaosEffectVertex(chaos_effectVertex, chaos_EffectParams, chaos_EffectTime);\n"
                + "    chaos_effectUv = chaos_effectVertex.uv;\n"
                + "    chaos_effectNormal = normalize(chaos_EffectNormalMat * chaos_effectVertex.normal);\n"
                + "}\n"
                + "vec4 chaos_effectPosition() {\n    chaos_effectResolve();\n"
                + "    return chaos_EffectModelMat * vec4(chaos_effectVertex.position, 1.0);\n}\n"
                + "vec3 chaos_effectNormalOut() {\n    chaos_effectResolve();\n"
                + "    return normalize(mat3(chaos_EffectModelMat) * chaos_effectVertex.normal);\n}\n"
                + "vec2 chaos_effectUvOut() {\n    chaos_effectResolve();\n    return chaos_effectVertex.uv;\n}\n"
                + "vec4 chaos_effectColorOut() {\n    chaos_effectResolve();\n    return chaos_effectVertex.color;\n}\n"
                + "vec3 chaos_effectTangentAxis(vec3 axis) {\n"
                + "    return normalize(mat3(chaos_EffectModelMat) * axis);\n}\n";
        return insertAfterDirectives(rewritten, declarations.toString()) + resolver;
    }

    /**
     * @param hasGeometryStage whether the program has a geometry stage, which would drop the effect varyings
     * @param glow whether this is the glowing-entity program: only pixels the hook marks emissive are kept,
     *             their alpha scaled by {@code emissive}, since the pack lights the ordinary program itself
     * @return the rewritten fragment stage, the source unchanged when the effect has no fragment hook, or
     *         {@code null} when the stage cannot host it
     */
    public static @Nullable String injectFragment(
            @Nullable String source, ChaosShaderEffect effect, boolean hasGeometryStage, boolean glow) {
        if (source == null || (effect.fragmentSource() == null && !glow)) {
            return source;
        }
        if (effect.fragmentSource() == null) {
            return null;
        }
        if (hasGeometryStage) {
            return null;
        }
        Matcher main = MAIN.matcher(source);
        if (!main.find()) {
            return null;
        }
        int mainStart = main.start();
        int mainEnd = main.end();
        if (main.find()) {
            return null;
        }
        String output = colourOutput(source);
        if (output == null) {
            return null;
        }
        boolean modern = isModern(source);

        String declarations = effectApi() + effect.fragmentSource() + "\n"
                + "uniform vec4 chaos_EffectParams;\n"
                + "uniform float chaos_EffectTime;\n"
                + "uniform int chaos_EffectBone;\n"
                + "uniform sampler2D chaos_EffectMask;\n"
                + "uniform int chaos_EffectHasMask;\n"
                + (modern ? "in" : "varying") + " vec2 chaos_effectUv;\n"
                + (modern ? "in" : "varying") + " vec3 chaos_effectNormal;\n";
        String renamed = source.substring(0, mainStart) + "void chaos_packMain()" + source.substring(mainEnd);
        String wrapper = "\nvoid main() {\n"
                + "    chaos_packMain();\n"
                + "    ChaosEffectFragment chaos_fragment = ChaosEffectFragment("
                + output + ", chaos_effectUv, normalize(chaos_effectNormal), 0.0, chaos_EffectBone,\n"
                + "            chaos_EffectHasMask != 0 ? " + (modern ? "texture" : "texture2D")
                + "(chaos_EffectMask, chaos_effectUv) : vec4(0.0));\n"
                + "    chaosEffectFragment(chaos_fragment, chaos_EffectParams, chaos_EffectTime);\n"
                + (glow
                        ? "    float chaos_glow = clamp(chaos_fragment.emissive, 0.0, 1.0);\n"
                        + "    if (chaos_glow <= 0.0) {\n        discard;\n    }\n"
                        + "    chaos_fragment.color.a *= chaos_glow;\n"
                        : "")
                + "    " + output + " = chaos_fragment.color;\n"
                + "}\n";
        return insertAfterDirectives(renamed, declarations) + wrapper;
    }

    private static @Nullable String colourOutput(String source) {
        if (source.contains("gl_FragData[0]")) {
            return "gl_FragData[0]";
        }
        if (containsIdentifier(source, "gl_FragColor")) {
            return "gl_FragColor";
        }
        Matcher located = LOCATION_ZERO_OUTPUT.matcher(source);
        if (located.find()) {
            return located.group(1);
        }
        Matcher first = FIRST_OUTPUT.matcher(source);
        return first.find() ? first.group(1) : null;
    }

    private static boolean isModern(String source) {
        Matcher version = VERSION.matcher(source);
        return version.find() && Integer.parseInt(version.group(1)) >= 130;
    }

    private static void declareIfMissing(
            StringBuilder declarations, String source, String name, String type, boolean modern) {
        if (!containsIdentifier(source, name)) {
            declarations.append(modern ? "in " : "attribute ").append(type).append(' ').append(name).append(";\n");
        }
    }

    private static String effectApi() {
        String api = effectApi;
        if (api == null) {
            api = ChaosGpuShaderSources.load(EFFECT_API_PATH) + "\n";
            effectApi = api;
        }
        return api;
    }

    private static String insertAfterDirectives(String source, String module) {
        Matcher matcher = DIRECTIVE_PREFIX.matcher(source);
        int insertAt = matcher.find() ? matcher.end() : 0;
        return source.substring(0, insertAt) + module + source.substring(insertAt);
    }

    private static boolean containsIdentifier(String source, String identifier) {
        return identifierPattern(identifier).matcher(source).find();
    }

    private static String replaceIdentifier(String source, String identifier, String replacement) {
        return identifierPattern(identifier).matcher(source).replaceAll(Matcher.quoteReplacement(replacement));
    }

    private static Pattern identifierPattern(String identifier) {
        return Pattern.compile("\\b" + Pattern.quote(identifier) + "\\b");
    }

    private enum Names {
        COMPATIBILITY("gl_Vertex.xyz", "gl_Normal", "gl_MultiTexCoord0.xy", "gl_Color"),
        CORE("vaPosition", "vaNormal", "vaUV0", "vaColor");

        private final String rawPosition;
        private final String rawNormal;
        private final String rawUv;
        private final String rawColor;

        Names(String rawPosition, String rawNormal, String rawUv, String rawColor) {
            this.rawPosition = rawPosition;
            this.rawNormal = rawNormal;
            this.rawUv = rawUv;
            this.rawColor = rawColor;
        }
    }
}
