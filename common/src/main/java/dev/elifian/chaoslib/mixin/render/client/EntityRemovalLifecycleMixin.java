package dev.elifian.chaoslib.mixin.render.client;

import dev.elifian.chaoslib.engine.entity.ChaosRetainedEntityManager;
import dev.elifian.chaoslib.renderer.hook.EntityRemovalLifecycleHooks;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Releases a retained entity's table slot when the client drops it.
 *
 * <p>{@code Entity.onClientRemoval()} fires for both the server-side and client-side copies of an entity
 * under an integrated server - two distinct Java objects on two distinct threads. Only the client-side copy
 * ever registers with {@link ChaosRetainedEntityManager} ({@link EntityLifecycleMixin} only ticks entities
 * reached through {@code ClientLevel}), so removal is unconditional here: the server-side copy was never
 * admitted and {@link ChaosRetainedEntityManager#remove} is a no-op for it.
 */
@Mixin(Entity.class)
public abstract class EntityRemovalLifecycleMixin {
    @Inject(method = "onClientRemoval", at = @At("TAIL"))
    private void chaoslib$removeRetainedEntity(CallbackInfo info) {
        EntityRemovalLifecycleHooks.removeRetainedEntity((Entity) (Object) this);
    }
}
