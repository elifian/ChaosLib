package dev.elifian.chaoslib.engine.block;

/**
 * Marker for a real {@code BlockEntity} whose visual is owned by a registered declarative population
 * renderer. Call {@link ChaosRetainedBlockEntityManager#markDirty} after changing visual state; ordinary
 * {@code BlockEntity#setChanged()} calls are intercepted automatically.
 */
public interface ChaosRetainedBlockEntity {
}
