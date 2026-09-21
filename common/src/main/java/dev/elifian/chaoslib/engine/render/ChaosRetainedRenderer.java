package dev.elifian.chaoslib.engine.render;

import dev.elifian.chaoslib.cache.ChaosLibCacheRegistry;
import dev.elifian.chaoslib.cache.object.GeoBone;
import java.util.Optional;

/**
 * Declarative retained renderer. {@link #define} runs once; no renderer callback runs once per visible
 * instance or render frame. Entity/block lifecycle code only publishes dirty state into persistent slots.
 */
public abstract class ChaosRetainedRenderer<E, S> {
    private ChaosRetainedDefinition<E, S> definition;

    protected abstract ChaosRetainedDefinition<E, S> define();

    /**
     * Resolves a bone from the selected model's immutable bind pose. Use it for attachment pivots; animated
     * offsets must come from the same captured state used by {@link #definition()}, avoiding GPU readback.
     */
    protected final Optional<GeoBone> getRestBone(S state, String boneName) {
        return ChaosLibCacheRegistry.getInstance().modelCache()
                .get(definition().modelResource().apply(state))
                .getBone(boneName);
    }

    public final ChaosRetainedDefinition<E, S> definition() {
        ChaosRetainedDefinition<E, S> existing = this.definition;
        if (existing == null) {
            existing = this.define();
            if (existing == null) {
                throw new IllegalStateException(getClass().getName() + ".define() returned null");
            }
            this.definition = existing;
        }
        return existing;
    }
}
