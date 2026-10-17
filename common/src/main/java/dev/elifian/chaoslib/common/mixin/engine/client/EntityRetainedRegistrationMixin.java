package dev.elifian.chaoslib.common.mixin.engine.client;

import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityManager;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Entity.class)
abstract class EntityRetainedRegistrationMixin implements ChaosRetainedEntityManager.RegisteredEntity {
    @Unique
    private ChaosRetainedEntityManager.@Nullable Registration chaoslib$retainedRegistration;

    @Override
    public ChaosRetainedEntityManager.@Nullable Registration chaoslib$retainedRegistration() {
        return this.chaoslib$retainedRegistration;
    }

    @Override
    public void chaoslib$setRetainedRegistration(ChaosRetainedEntityManager.@Nullable Registration registration) {
        this.chaoslib$retainedRegistration = registration;
    }
}
