package dev.elifian.chaoslib.common.api.animatable;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.entity.LivingEntity;

/** Living entity rendered through geo models. */
@ChaosApi.Since("2.2.0")
public interface GeoLivingEntity extends GeoAnimatable {
    @Override
    default double getTick() {
        if (this instanceof LivingEntity livingEntity) {
            return livingEntity.tickCount;
        }

        return 0.0d;
    }
}
