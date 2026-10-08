package dev.elifian.chaoslib.common.engine.render;

import dev.elifian.chaoslib.common.cache.ChaosLibCacheRegistry;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import java.util.Optional;

public abstract class ChaosRetainedRenderer<E, S> {
    private ChaosRetainedDefinition<E, S> definition;

    protected abstract ChaosRetainedDefinition<E, S> define();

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
