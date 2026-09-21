package dev.elifian.chaoslib.engine.entity;

/**
 * Marker for an entity rendered exclusively by the retained {@link ChaosEngineEntityScene}.
 *
 * <p>Visual assets and pose-to-clip mapping belong to its registered
 * {@code dev.elifian.chaoslib.engine.render.ChaosRetainedRenderer}; entity logic only exposes the state
 * read by that definition. Minecraft's {@code EntityRenderer} remains a dispatcher adapter for labels,
 * shadows and overlays and never submits model geometry.
 */
public interface ChaosRetainedEntity {
}
