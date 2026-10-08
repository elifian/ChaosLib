package dev.elifian.chaoslib.common.engine.render;

import dev.elifian.chaoslib.common.engine.entity.ChaosPosedRetainedEntity;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityPose;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.world.entity.Entity;

@ClientOnly
public abstract class ChaosPosedRetainedEntityRenderer<E extends Entity & ChaosPosedRetainedEntity>
        extends ChaosStatefulRetainedEntityRenderer<E, ChaosRetainedEntityPose> {
    @Override
    protected final ChaosRetainedEntityPose state(E entity) {
        return entity.currentPose();
    }

    @Override
    protected final ChaosRenderPose pose(ChaosRetainedEntityPose state) {
        return state;
    }
}
