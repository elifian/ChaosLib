package dev.elifian.chaoslib.common.engine.render;

public abstract class ChaosRetainedRenderer<E, S> {
    private ChaosRetainedDefinition<E, S> definition;

    protected abstract ChaosRetainedDefinition<E, S> define();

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
