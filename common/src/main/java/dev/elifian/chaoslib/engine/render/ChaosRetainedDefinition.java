package dev.elifian.chaoslib.engine.render;

import dev.elifian.chaoslib.engine.entity.ChaosRetainedEntityAppearance;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.function.ToDoubleFunction;

/** Immutable renderer definition built once at registration, never once per visible object. */
public record ChaosRetainedDefinition<E, S>(
        ChaosRetainedModel model,
        ChaosInstanceLayout instanceLayout,
        Function<E, S> state,
        Function<S, ChaosRenderPose> pose,
        Function<S, ResourceLocation> modelResource,
        Function<S, ResourceLocation> animationResource,
        ToDoubleFunction<S> boundingRadius,
        ToIntFunction<S> tint,
        boolean phaseByPosition,
        List<ChaosRenderPass<S>> passes
) {
    public ChaosRetainedDefinition {
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(instanceLayout, "instanceLayout");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(pose, "pose");
        Objects.requireNonNull(tint, "tint");
        Objects.requireNonNull(modelResource, "modelResource");
        Objects.requireNonNull(animationResource, "animationResource");
        Objects.requireNonNull(boundingRadius, "boundingRadius");
        passes = List.copyOf(passes);
        if (passes.isEmpty()) {
            throw new IllegalArgumentException("A population renderer requires at least one pass");
        }
    }

    public static <E, S> Builder<E, S> builder(ChaosRetainedModel model) {
        return new Builder<>(model);
    }


    public ChaosRetainedEntityAppearance appearance(S state, ChaosRenderPass<S> pass) {
        ChaosRenderPose selected = this.pose.apply(state);
        ChaosMaterial material = pass.material(state);
        return new ChaosRetainedEntityAppearance(
                Objects.requireNonNull(this.modelResource.apply(state), "model selector returned null"),
                material.texture(), material.mode(), this.animationResource.apply(state), selected.clipName(),
                selected.animationSpeed(), (float) this.boundingRadius.applyAsDouble(state),
                this.tint.applyAsInt(state), this.phaseByPosition, selected.transitionTicks());
    }

    public static final class Builder<E, S> {
        private final ChaosRetainedModel model;
        private ChaosInstanceLayout layout = ChaosInstanceLayout.STANDARD;
        private Function<E, S> state;
        private Function<S, ChaosRenderPose> pose;
        private Function<S, ResourceLocation> modelResource;
        private Function<S, ResourceLocation> animationResource;
        private ToDoubleFunction<S> boundingRadius;
        private ToIntFunction<S> tint = ignored -> ChaosRetainedEntityAppearance.NO_TINT;
        private boolean phaseByPosition;
        private final List<ChaosRenderPass<S>> passes = new ArrayList<>();

        private Builder(ChaosRetainedModel model) {
            this.model = Objects.requireNonNull(model, "model");
            this.modelResource = ignored -> model.model();
            this.animationResource = ignored -> model.animation();
            this.boundingRadius = ignored -> model.boundingRadius();
        }
        public Builder<E, S> instanceLayout(ChaosInstanceLayout layout) {
            this.layout = Objects.requireNonNull(layout, "layout");
            return this;
        }

        public Builder<E, S> state(Function<E, S> state) {
            this.state = Objects.requireNonNull(state, "state");
            return this;
        }

        public Builder<E, S> pose(Function<S, ChaosRenderPose> pose) {
            this.pose = Objects.requireNonNull(pose, "pose");
            return this;
        }

        public Builder<E, S> tint(ToIntFunction<S> tint) {
            this.tint = Objects.requireNonNull(tint, "tint");
            return this;
        }

        /** Selects a model only when dirty state is admitted or refreshed. */
        public Builder<E, S> modelResource(Function<S, ResourceLocation> modelResource) {
            this.modelResource = Objects.requireNonNull(modelResource, "modelResource");
            return this;
        }

        /** Selects an animation resource only when dirty state is admitted or refreshed. */
        public Builder<E, S> animationResource(Function<S, ResourceLocation> animationResource) {
            this.animationResource = Objects.requireNonNull(animationResource, "animationResource");
            return this;
        }

        /** Selects culling bounds only when dirty state is admitted or refreshed. */
        public Builder<E, S> boundingRadius(ToDoubleFunction<S> boundingRadius) {
            this.boundingRadius = Objects.requireNonNull(boundingRadius, "boundingRadius");
            return this;
        }


        public Builder<E, S> phaseByPosition(boolean phaseByPosition) {
            this.phaseByPosition = phaseByPosition;
            return this;
        }

        public Builder<E, S> pass(ChaosRenderPass<S> pass) {
            this.passes.add(Objects.requireNonNull(pass, "pass"));
            return this;
        }

        public ChaosRetainedDefinition<E, S> build() {
            return new ChaosRetainedDefinition<>(this.model, this.layout,
                    Objects.requireNonNull(this.state, "state"), Objects.requireNonNull(this.pose, "pose"),
                    this.modelResource, this.animationResource, this.boundingRadius,
                    this.tint, this.phaseByPosition, this.passes);
        }
    }
}
