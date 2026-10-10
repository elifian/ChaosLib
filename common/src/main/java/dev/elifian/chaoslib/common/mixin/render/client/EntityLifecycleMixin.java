package dev.elifian.chaoslib.common.mixin.render.client;

import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityManager;
import dev.elifian.chaoslib.common.renderer.hook.EntityLifecycleHooks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class EntityLifecycleMixin {
    @Inject(
            method = "tickNonPassenger",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V", shift = At.Shift.AFTER)
    )
    private void chaoslib$tickRetainedEntity(Entity entity, CallbackInfo info) {
        EntityLifecycleHooks.tickRetainedEntity(entity);
    }
}
