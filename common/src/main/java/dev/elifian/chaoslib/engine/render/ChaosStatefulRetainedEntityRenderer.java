package dev.elifian.chaoslib.engine.render;

import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.world.entity.Entity;

/**
 * {@link ChaosRetainedEntityRenderer} assembled from small overridable hooks instead of a hand-built
 * {@link ChaosRetainedDefinition.Builder} chain - mirrors GeckoLib's {@code GeoModel} split of model,
 * texture and animation resolution into separate methods:
 *
 * <pre>{@code
 * public final class ExampleRenderer extends ChaosStatefulRetainedEntityRenderer<ExampleEntity, Boolean> {
 *     protected ChaosRetainedModel model() {
 *         return ExampleModel.INSTANCE;
 *     }
 *
 *     protected Boolean state(ExampleEntity entity) {
 *         return entity.isActive();
 *     }
 *
 *     protected ChaosRenderPose pose(Boolean active) {
 *         return active ? ACTIVE : IDLE;
 *     }
 * }
 * }</pre>
 */
@ClientOnly
public abstract class ChaosStatefulRetainedEntityRenderer<E extends Entity, S> extends ChaosRetainedEntityRenderer<E, S> {
    /** The model/texture/animation resources shared by every instance of this population. */
    protected abstract ChaosRetainedModel model();

    /** Extracts the render state driving {@link #pose} for one entity instance. */
    protected abstract S state(E entity);

    /** Resolves the clip (and optional per-state model/animation override) for a state value. */
    protected abstract ChaosRenderPose pose(S state);

    /** Whether animation phase is offset per world position, decorrelating identical instances. */
    protected boolean phaseByPosition() {
        return false;
    }

    /** Body material for the default single pass. Override for translucent or emissive bodies. */
    protected ChaosMaterial material(ChaosRetainedModel model) {
        return ChaosMaterial.cutout(model.texture());
    }

    /**
     * Declares render passes. Default: one always-on {@code "body"} pass using {@link #material}.
     * Override to add further passes (glow layers, extra materials, ...).
     */
    protected void passes(ChaosRetainedDefinition.Builder<E, S> builder, ChaosRetainedModel model) {
        builder.pass(ChaosRenderPass.always("body", material(model)));
    }

    @Override
    protected final ChaosRetainedDefinition<E, S> define() {
        ChaosRetainedModel model = model();
        ChaosRetainedDefinition.Builder<E, S> builder = ChaosRetainedDefinition.<E, S>builder(model)
                .state(this::state)
                .pose(this::pose)
                .phaseByPosition(this.phaseByPosition());
        passes(builder, model);
        return builder.build();
    }
}
