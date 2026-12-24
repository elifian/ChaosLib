package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Sampler state that lives apart from textures. A non-null {@code compare} makes a depth comparison sampler; the
 * comparison is written for a standard depth range and backends mirror it for reversed-Z host depth.
 */
@ChaosApi.Since("3.1.0")
public record ChaosGpuSamplerDescriptor(Filter minFilter, Filter magFilter, MipmapMode mipmapMode, Wrap wrapU, Wrap wrapV, Wrap wrapW, ChaosGpuCompare compare) {
    public enum Filter {
        NEAREST,
        LINEAR
    }

    public enum MipmapMode {
        NONE,
        NEAREST,
        LINEAR
    }

    public enum Wrap {
        CLAMP_TO_EDGE,
        REPEAT,
        MIRRORED_REPEAT
    }

    public static final ChaosGpuSamplerDescriptor NEAREST_CLAMP = of(Filter.NEAREST, Wrap.CLAMP_TO_EDGE);
    public static final ChaosGpuSamplerDescriptor LINEAR_CLAMP = of(Filter.LINEAR, Wrap.CLAMP_TO_EDGE);
    public static final ChaosGpuSamplerDescriptor LINEAR_REPEAT = of(Filter.LINEAR, Wrap.REPEAT);
    public static final ChaosGpuSamplerDescriptor SHADOW = new ChaosGpuSamplerDescriptor(Filter.LINEAR, Filter.LINEAR, MipmapMode.NONE, Wrap.CLAMP_TO_EDGE, Wrap.CLAMP_TO_EDGE, Wrap.CLAMP_TO_EDGE, ChaosGpuCompare.LESS_EQUAL);

    public static ChaosGpuSamplerDescriptor of(Filter filter, Wrap wrap) {
        return new ChaosGpuSamplerDescriptor(filter, filter, MipmapMode.NONE, wrap, wrap, wrap, null);
    }

    public ChaosGpuSamplerDescriptor withMipmaps(MipmapMode mode) {
        return new ChaosGpuSamplerDescriptor(this.minFilter, this.magFilter, mode, this.wrapU, this.wrapV, this.wrapW, this.compare);
    }

    public ChaosGpuSamplerDescriptor withCompare(ChaosGpuCompare compare) {
        return new ChaosGpuSamplerDescriptor(this.minFilter, this.magFilter, this.mipmapMode, this.wrapU, this.wrapV, this.wrapW, compare);
    }

    /** The comparison that gives the same result when depth is stored as {@code 1 - depth}. */
    public static ChaosGpuCompare mirrored(ChaosGpuCompare compare) {
        return switch (compare) {
            case LESS -> ChaosGpuCompare.GREATER;
            case LESS_EQUAL -> ChaosGpuCompare.GREATER_EQUAL;
            case GREATER -> ChaosGpuCompare.LESS;
            case GREATER_EQUAL -> ChaosGpuCompare.LESS_EQUAL;
            case NEVER, EQUAL, NOT_EQUAL, ALWAYS -> compare;
        };
    }
}
