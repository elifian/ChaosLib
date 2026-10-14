package dev.elifian.chaoslib.common.api.render;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Shading and animation clock of the retained renderer, client side, applied from the next frame. Under a shader
 * pack only alphaCutoff and animationTickSeconds matter, the pack does its own lighting.
 *
 * @param alphaCutoff texels with lower alpha are discarded
 * @param ambient diffuse floor, 0-1, for faces turned away from both lights
 * @param diffuse weight of the two directional lights, 0-1
 * @param animationTickSeconds animation tick length for time-based queries, 1/20 by default
 */
@ChaosApi.Since("2.2.0")
public record ChaosRetainedRenderSettings(
        float alphaCutoff,
        float ambient,
        float diffuse,
        float light0X, float light0Y, float light0Z,
        float light1X, float light1Y, float light1Z,
        double animationTickSeconds) {
    /** Defaults matching vanilla entity shading. */
    public static final ChaosRetainedRenderSettings DEFAULT = new ChaosRetainedRenderSettings(
            0.1f, 0.4f, 0.6f, 0.2f, 1.0f, -0.7f, -0.2f, 1.0f, 0.7f, 1.0d / 20.0d);

    private static volatile ChaosRetainedRenderSettings current = DEFAULT;

    public ChaosRetainedRenderSettings {
        if (alphaCutoff < 0.0f || alphaCutoff > 1.0f || ambient < 0.0f || ambient > 1.0f
                || diffuse < 0.0f || diffuse > 1.0f || !(animationTickSeconds > 0.0d)) {
            throw new IllegalArgumentException("Invalid retained render settings");
        }
    }

    public static ChaosRetainedRenderSettings get() {
        return current;
    }

    public static void set(ChaosRetainedRenderSettings settings) {
        current = settings;
    }

    public ChaosRetainedRenderSettings withAlphaCutoff(float value) {
        return new ChaosRetainedRenderSettings(value, ambient, diffuse,
                light0X, light0Y, light0Z, light1X, light1Y, light1Z, animationTickSeconds);
    }

    public ChaosRetainedRenderSettings withShading(float ambientValue, float diffuseValue) {
        return new ChaosRetainedRenderSettings(alphaCutoff, ambientValue, diffuseValue,
                light0X, light0Y, light0Z, light1X, light1Y, light1Z, animationTickSeconds);
    }

    public ChaosRetainedRenderSettings withAnimationTickSeconds(double value) {
        return new ChaosRetainedRenderSettings(alphaCutoff, ambient, diffuse,
                light0X, light0Y, light0Z, light1X, light1Y, light1Z, value);
    }
}
