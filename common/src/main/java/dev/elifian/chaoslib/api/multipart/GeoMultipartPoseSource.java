package dev.elifian.chaoslib.api.multipart;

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
    /** Parts are visual only and never participate in authoritative server queries. */
    CLIENT_VISUAL_ONLY
}
