package dev.elifian.chaoslib.compat.oculus;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.gpu.render.ChaosShaderRenderPhase;
import dev.elifian.chaoslib.compat.oculus.access.IrisRenderingPipelineAccess;
import dev.elifian.chaoslib.compat.oculus.access.ProgramSourceAccess;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.pipeline.programs.ShaderKey;
import net.irisshaders.iris.shaderpack.programs.ProgramFallbackResolver;
import net.irisshaders.iris.shaderpack.programs.ProgramSet;
import net.irisshaders.iris.shaderpack.programs.ProgramSource;
import net.irisshaders.iris.shadows.ShadowRenderingState;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormat;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Pattern;

public final class ChaosIrisShaderPackProgramCompiler {
    private static final Pattern ENTITY_GENERATED_NORMALS_CALL = Pattern.compile(
            "(?m)^(\\s*)if \\(!noGeneratedNormals\\) GenerateNormals\\(normalM, colorP\\);\\s*$"
    );
    private static final Pattern BLOCK_ENTITY_GENERATED_NORMALS_CALL = Pattern.compile(
            "(?m)^(\\s*)GenerateNormals\\(normalM, colorP\\);\\s*$"
    );
    private static final Map<IrisRenderingPipeline, Map<CacheKey, Optional<ShaderProgram>>> SHADER_CACHE = new WeakHashMap<>();
    private static final Map<ProgramSet, ProgramFallbackResolver> RESOLVER_CACHE = new WeakHashMap<>();
    private static final Set<String> LOGGED_FAILURES = new HashSet<>();
    private static int programCounter;

    private ChaosIrisShaderPackProgramCompiler() {
    }

    public static synchronized void invalidateAll() {
        SHADER_CACHE.clear();
        RESOLVER_CACHE.clear();
        LOGGED_FAILURES.clear();
    }

    public static synchronized @Nullable ShaderProgram getShader(ChaosShaderRenderPhase phase, RenderLayer renderLayer) {
        WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();
        if (!(pipeline instanceof IrisRenderingPipeline irisPipeline)) {
            return null;
        }

        boolean shadowPass = ShadowRenderingState.areShadowsCurrentlyBeingRendered();
        ShaderKey shaderKey = selectShaderKey(phase, renderLayer, shadowPass);
        CacheKey key = new CacheKey(shaderKey, phase);

        Map<CacheKey, Optional<ShaderProgram>> pipelineCache = SHADER_CACHE.computeIfAbsent(irisPipeline, ignored -> new HashMap<>());
        Optional<ShaderProgram> cached = pipelineCache.get(key);
        if (cached != null) {
            return cached.orElse(null);
        }

        ShaderProgram shader = createShader(irisPipeline, key);
        pipelineCache.put(key, Optional.ofNullable(shader));
        return shader;
    }

    private static @Nullable ShaderProgram createShader(IrisRenderingPipeline pipeline, CacheKey key) {
        IrisRenderingPipelineAccess pipelineAccess = (IrisRenderingPipelineAccess) pipeline;
        ProgramSet programSet = pipelineAccess.getProgramSet();
        if (programSet == null) {
            logFailureOnce("missing-program-set", "Chaos Iris shaderpack program unavailable: pipeline has no ProgramSet");
            return null;
        }

        ProgramFallbackResolver resolver = RESOLVER_CACHE.computeIfAbsent(programSet, ProgramFallbackResolver::new);
        ProgramSource sourceReference = resolver.resolve(key.shaderKey().getProgram()).orElse(null);
        if (sourceReference == null || sourceReference.getVertexSource().isEmpty() || sourceReference.getFragmentSource().isEmpty()) {
            logFailureOnce("missing-source-" + key.shaderKey().getProgram(), "Chaos Iris shaderpack program unavailable: shaderpack source {} is missing vertex or fragment source", key.shaderKey().getProgram());
            return null;
        }

        ProgramSource source = copySource(
                "chaoslib_" + key.shaderKey().getProgram().name().toLowerCase(Locale.ROOT) + "_" + programCounter++,
                sourceReference,
                programSet,
                key.phase()
        );

        try {
            if (key.shaderKey().isShadow()) {
                return pipelineAccess.invokeCreateShadowShaderInternal(
                        source.getName(),
                        source,
                        key.shaderKey().getProgram(),
                        key.shaderKey().getAlphaTest(),
                        key.shaderKey().getVertexFormat(),
                        key.shaderKey().isIntensity(),
                        key.shaderKey().shouldIgnoreLightmap(),
                        key.shaderKey().isText()
                );
            }

            return pipelineAccess.invokeCreateShaderInternal(
                    source.getName(),
                    source,
                    key.shaderKey().getProgram(),
                    key.shaderKey().getAlphaTest(),
                    key.shaderKey().getVertexFormat(),
                    key.shaderKey().getFogMode(),
                    key.shaderKey().isIntensity(),
                    key.shaderKey().shouldIgnoreLightmap(),
                    key.shaderKey().isGlint(),
                    key.shaderKey().isText()
            );
        } catch (IOException | RuntimeException exception) {
            return null;
        }
    }

    private static void logFailureOnce(String key, String message, Object... args) {
        LOGGED_FAILURES.add(key);
    }

    private static ProgramSource copySource(String name, ProgramSource source, ProgramSet programSet, ChaosShaderRenderPhase phase) {
        ProgramSourceAccess sourceAccess = (ProgramSourceAccess) source;
        String vertexSource = source.getVertexSource().orElse(null);
        String fragmentSource = mutateFragmentSourceForPhase(source.getFragmentSource().orElse(null), phase);
        return new ProgramSource(
                name,
                vertexSource,
                source.getGeometrySource().orElse(null),
                source.getTessControlSource().orElse(null),
                source.getTessEvalSource().orElse(null),
                fragmentSource,
                programSet,
                sourceAccess.getShaderProperties(),
                sourceAccess.getBlendModeOverride()
        );
    }

    private static String mutateFragmentSourceForPhase(@Nullable String fragmentSource, ChaosShaderRenderPhase phase) {
        if (fragmentSource == null) {
            return null;
        }

        return switch (phase) {
            case ENTITIES -> ENTITY_GENERATED_NORMALS_CALL.matcher(fragmentSource)
                    .replaceAll("$1/* ChaosLib: generated normals disabled for geo entities */");
            case BLOCK_ENTITIES -> BLOCK_ENTITY_GENERATED_NORMALS_CALL.matcher(fragmentSource)
                    .replaceAll("$1/* ChaosLib: generated normals disabled for geo block entities */");
            default -> fragmentSource;
        };
    }

    private static ShaderKey selectShaderKey(ChaosShaderRenderPhase phase, RenderLayer renderLayer, boolean shadowPass) {
        if (shadowPass) {
            return ShaderKey.SHADOW_ENTITIES_CUTOUT;
        }

        String layerName = renderLayer.toString().toLowerCase(Locale.ROOT);
        boolean translucent = layerName.contains("translucent") || layerName.contains("tripwire");
        boolean cutout = layerName.contains("cutout") || layerName.contains("decal") || layerName.contains("smooth");

        return switch (phase) {
            case BLOCK_ENTITIES, NONE, OUTLINE -> translucent
                    ? ShaderKey.BE_TRANSLUCENT
                    : ShaderKey.BLOCK_ENTITY_DIFFUSE;
            case ENTITIES -> translucent
                    ? ShaderKey.ENTITIES_TRANSLUCENT
                    : (cutout ? ShaderKey.ENTITIES_CUTOUT_DIFFUSE : ShaderKey.ENTITIES_CUTOUT);
        };
    }

    private record CacheKey(ShaderKey shaderKey, ChaosShaderRenderPhase phase) {
    }
}
