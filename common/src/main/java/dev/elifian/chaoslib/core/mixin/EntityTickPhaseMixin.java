package dev.elifian.chaoslib.core.mixin;

import dev.elifian.chaoslib.common.tick.ChaosTickSpreadEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Entity.class)
abstract class EntityTickPhaseMixin implements ChaosTickSpreadEntity {
    @Unique
    private float chaoslib$tickPhase = -1.0f;

    @Override
    public float chaoslib$tickPhase() {
        return this.chaoslib$tickPhase;
    }

    @Override
    public void chaoslib$setTickPhase(float phase) {
        this.chaoslib$tickPhase = phase;
    }
}
