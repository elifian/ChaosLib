package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.config.ChaosAmdRenderingSafetyMode;
import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ClientOnly
public final class ChaosGpuRuntimePolicy {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChaosGpuRuntimePolicy.class);
    public enum AnimationBackendMode {
        COMPUTE,
        TRANSFORM_FEEDBACK,
        NONE
    }

    public enum ResolvedBackendMode {
        COMPUTE,
        TRANSFORM_FEEDBACK,
        NONE
    }

    private static boolean initialized;
    private static boolean computeCapable;
    private static boolean animationTransformFeedbackCapable;
    private static boolean resolvedTransformFeedbackCapable;

    private ChaosGpuRuntimePolicy() {
    }

    public static synchronized void initialize() {
        if (initialized) {
            return;
        }

        initialized = true;
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        boolean textureBuffers = gpu.supports(ChaosGpuFeature.TEXTURE_BUFFER);
        computeCapable = textureBuffers && gpu.supports(ChaosGpuFeature.COMPUTE);
        animationTransformFeedbackCapable = textureBuffers && gpu.supports(ChaosGpuFeature.TRANSFORM_FEEDBACK);
        resolvedTransformFeedbackCapable = textureBuffers && gpu.supports(ChaosGpuFeature.GLSL_150);

        LOGGER.info("[ChaosLib GPU] vendor='{}' renderer='{}' version='{}' amdAtiRadeon={} computeCapable={} -> animationBackend={} resolvedBackend={}",
                gpu.vendor(),
                gpu.renderer(),
                gpu.version(),
                ChaosGpuDriverInfo.isAmdAtiRadeon(),
                computeCapable,
                getAnimationBackendMode(),
                getResolvedBackendMode());
    }

    public static AnimationBackendMode getAnimationBackendMode() {
        initialize();
        if (computeCapable && !shouldUseAmdSafeBackend()) {
            return AnimationBackendMode.COMPUTE;
        }
        return animationTransformFeedbackCapable ? AnimationBackendMode.TRANSFORM_FEEDBACK : AnimationBackendMode.NONE;
    }

    public static ResolvedBackendMode getResolvedBackendMode() {
        initialize();
        if (computeCapable && !shouldUseAmdSafeBackend()) {
            return ResolvedBackendMode.COMPUTE;
        }
        return resolvedTransformFeedbackCapable ? ResolvedBackendMode.TRANSFORM_FEEDBACK : ResolvedBackendMode.NONE;
    }

    public static boolean shouldUseAmdSafeBackend() {
        return switch (ChaosLibClientConfig.rendering().amdRenderingSafetyMode) {
            case FORCE_DEFAULT -> false;
            case FORCE_AMD_SAFE -> true;
            case AUTO -> ChaosGpuDriverInfo.isAmdAtiRadeon();
        };
    }

    public static boolean isTextureBufferSupported() {
        return ChaosGpu.executor().supports(ChaosGpuFeature.TEXTURE_BUFFER);
    }

    public static boolean isInstancingSupported() {
        return ChaosGpu.executor().supports(ChaosGpuFeature.INSTANCED_DRAW)
                && ChaosGpu.executor().supports(ChaosGpuFeature.INSTANCED_ARRAYS);
    }

    public static boolean isCoreGpuShaderSupported() {
        return ChaosGpu.executor().supports(ChaosGpuFeature.GLSL_150);
    }

    public static boolean isShaderPackTransformFeedbackSupported() {
        return isTextureBufferSupported() && isCoreGpuShaderSupported();
    }
}
