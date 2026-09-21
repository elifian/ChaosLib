package dev.elifian.chaoslib.animatable.cache;

/**
 * Separates independently-driven controller state: {@link #CLIENT_VISUAL} is advanced once per render frame
 * by the GPU appearance pipeline, {@link #CLIENT_PREDICTED_HITBOX} is advanced once per client tick by local
 * hitbox prediction ({@code GeoMultipartClientAnimationRuntime}), and {@link #SERVER_AUTHORITATIVE} is
 * advanced once per server tick. Each side owns its own controller instances so none of these drivers observe
 * or corrupt another's blend/transition timing.
 */
public enum AnimationRuntimeSide {
    CLIENT_VISUAL,
    CLIENT_PREDICTED_HITBOX,
    SERVER_AUTHORITATIVE
}
