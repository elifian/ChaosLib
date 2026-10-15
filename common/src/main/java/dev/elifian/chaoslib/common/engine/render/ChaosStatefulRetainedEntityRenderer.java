package dev.elifian.chaoslib.common.engine.render;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.world.entity.Entity;

@ClientOnly
public abstract class ChaosStatefulRetainedEntityRenderer<E extends Entity, S> extends ChaosRetainedEntityRenderer<E,
        S> {
    protected abstract ChaosRetainedModel model();

    protected abstract S state(E entity);

    protected abstract ChaosRenderPose pose(S state);

    protected boolean phaseByPosition() {
        return false;
    }

    protected ChaosMaterial material(ChaosRetainedModel model) {
        return ChaosMaterial.cutout(model.texture());
    }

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
