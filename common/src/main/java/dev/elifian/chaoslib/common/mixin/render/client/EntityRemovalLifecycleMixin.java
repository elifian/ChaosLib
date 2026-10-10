package dev.elifian.chaoslib.common.mixin.render.client;

import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityManager;
import dev.elifian.chaoslib.common.renderer.hook.EntityRemovalLifecycleHooks;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityRemovalLifecycleMixin {
    @Inject(method = "onClientRemoval", at = @At("TAIL"))
    private void chaoslib$removeRetainedEntity(CallbackInfo info) {
        EntityRemovalLifecycleHooks.removeRetainedEntity((Entity) (Object) this);
    }
}
