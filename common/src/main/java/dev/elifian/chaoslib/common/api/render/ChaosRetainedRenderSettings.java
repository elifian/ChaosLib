package dev.elifian.chaoslib.common.api.render;

/**
 * Shading and animation-clock parameters of the retained (GPU-driven) renderer. Client side only; changes
 * apply from the next frame. With a shader pack active the pack does its own lighting, so only
 * {@code alphaCutoff} and {@code animationTickSeconds} have an effect there.
 *
 * @param alphaCutoff texels with lower alpha are discarded
 * @param ambient diffuse floor for faces pointing away from both lights, in [0, 1]
 * @param diffuse weight of the two directional lights, in [0, 1]
 * @param light0X first light direction
 * @param light1X second light direction
 * @param animationTickSeconds length of one animation tick used for time-based queries, default {@code 1/20}
 */
public record ChaosRetainedRenderSettings(
        float alphaCutoff,
        float ambient,
        float diffuse,
        float light0X, float light0Y, float light0Z,
        float light1X, float light1Y, float light1Z,
        double animationTickSeconds) {
    /** The library defaults, matching vanilla entity shading. */
    public static final ChaosRetainedRenderSettings DEFAULT = new ChaosRetainedRenderSettings(
            0.1f, 0.4f, 0.6f, 0.2f, 1.0f, -0.7f, -0.2f, 1.0f, 0.7f, 1.0d / 20.0d);

    private static volatile ChaosRetainedRenderSettings current = DEFAULT;

    public ChaosRetainedRenderSettings {
        if (alphaCutoff < 0.0f || alphaCutoff > 1.0f || ambient < 0.0f || ambient > 1.0f
                || diffuse < 0.0f || diffuse > 1.0f || !(animationTickSeconds > 0.0d)) {
            throw new IllegalArgumentException("Invalid retained render settings");
        }
    }

    /** The settings currently in effect. */
    public static ChaosRetainedRenderSettings get() {
        return current;
    }

    /** Replaces the settings in effect. */
    public static void set(ChaosRetainedRenderSettings settings) {
        current = settings;
    }

    /** Copy with a different alpha cutoff. */
    public ChaosRetainedRenderSettings withAlphaCutoff(float value) {
        return new ChaosRetainedRenderSettings(value, ambient, diffuse,
                light0X, light0Y, light0Z, light1X, light1Y, light1Z, animationTickSeconds);
    }

    /** Copy with different ambient/diffuse weights. */
    public ChaosRetainedRenderSettings withShading(float ambientValue, float diffuseValue) {
        return new ChaosRetainedRenderSettings(alphaCutoff, ambientValue, diffuseValue,
                light0X, light0Y, light0Z, light1X, light1Y, light1Z, animationTickSeconds);
    }

    /** Copy with a different animation tick length. */
    public ChaosRetainedRenderSettings withAnimationTickSeconds(double value) {
        return new ChaosRetainedRenderSettings(alphaCutoff, ambient, diffuse,
                light0X, light0Y, light0Z, light1X, light1Y, light1Z, value);
    }
}
