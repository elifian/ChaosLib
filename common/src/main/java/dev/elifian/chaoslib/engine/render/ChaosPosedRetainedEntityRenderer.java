package dev.elifian.chaoslib.engine.render;

import dev.elifian.chaoslib.engine.entity.ChaosPosedRetainedEntity;
import dev.elifian.chaoslib.engine.entity.ChaosRetainedEntityPose;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.world.entity.Entity;

/**
 * {@link ChaosStatefulRetainedEntityRenderer} for a {@link ChaosPosedRetainedEntity} whose own
 * {@link ChaosPosedRetainedEntity#currentPose()} is the entire render state - {@code state}/{@code pose} are
 * pre-wired, so only {@link #model()} (and, if needed, {@link #material}/{@link #passes}) remain to
 * override:
 *
 * <pre>{@code
 * public final class DragonRenderer extends ChaosPosedRetainedEntityRenderer<DragonMobExample> {
 *     protected ChaosRetainedModel model() {
 *         return DragonMobModelExample.INSTANCE;
 *     }
 * }
 * }</pre>
 */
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
