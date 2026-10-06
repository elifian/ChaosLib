package dev.elifian.chaoslib.common.api.animatable;

import net.minecraft.world.entity.LivingEntity;

/** Marker interface for living entities rendered through ChaosLib geo models. */
public interface GeoLivingEntity extends GeoAnimatable {
    /**
     * Returns the animation clock for the current living entity instance.
     */
    @Override
    default double getTick() {
        if (this instanceof LivingEntity livingEntity) {
            return livingEntity.tickCount;
        }

        return 0.0d;
    }
}
