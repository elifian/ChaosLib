package dev.elifian.chaoslib.common.api.multipart;

/**
 * Selects where authoritative multipart poses are produced.
 */
public enum GeoMultipartPoseSource {
    /** The entity writes deterministic poses on the logical server. */
    SERVER,
    /** The common animation runtime evaluates the same geo and animation assets on the server. */
    SERVER_ANIMATION,
    /** An external server system writes poses through {@link GeoMultipartPoseProvider}. */
    EXTERNAL_SERVER,
    CLIENT_VISUAL_ONLY
}
