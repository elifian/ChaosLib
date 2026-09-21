package dev.elifian.chaoslib.engine.render;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Declarative retained draw pass. Admission and material selection run only when instance state is
 * published as dirty, never once per visible instance per frame.
 */
public final class ChaosRenderPass<S> {
    private final String name;
    private final Function<S, ChaosMaterial> material;
    private final Predicate<S> enabled;

    public ChaosRenderPass(String name, ChaosMaterial material, Predicate<S> enabled) {
        this(name, ignored -> material, enabled);
        Objects.requireNonNull(material, "material");
    }

    public ChaosRenderPass(String name, Function<S, ChaosMaterial> material, Predicate<S> enabled) {
        this.name = Objects.requireNonNull(name, "name");
        this.material = Objects.requireNonNull(material, "material");
        this.enabled = Objects.requireNonNull(enabled, "enabled");
    }

    public String name() {
        return this.name;
    }

    public ChaosMaterial material(S state) {
        return Objects.requireNonNull(this.material.apply(state), "material selector returned null");
    }

    public Predicate<S> enabled() {
        return this.enabled;
    }

    public static <S> ChaosRenderPass<S> always(String name, ChaosMaterial material) {
        return new ChaosRenderPass<>(name, material, ignored -> true);
    }

    public static <S> ChaosRenderPass<S> dynamic(
            String name,
            Function<S, ChaosMaterial> material,
            Predicate<S> enabled
    ) {
        return new ChaosRenderPass<>(name, material, enabled);
    }
}
