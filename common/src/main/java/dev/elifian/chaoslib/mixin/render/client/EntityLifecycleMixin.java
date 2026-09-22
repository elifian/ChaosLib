package dev.elifian.chaoslib.mixin.render.client;

import dev.elifian.chaoslib.engine.entity.ChaosRetainedEntityManager;
import dev.elifian.chaoslib.renderer.hook.EntityLifecycleHooks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Bridges vanilla entity movement to {@link ChaosRetainedEntityManager}. Position updates ride the entity's
 * own tick (20/s), not its render calls, so a stationary registered entity costs nothing beyond what
 * {@link ChaosRetainedEntityManager#tick} itself does each tick.
 *
 * <p>{@code ClientLevel.tickNonPassenger} is where vanilla itself brackets an entity's per-tick movement for
 * render interpolation: it calls {@code entity.setOldPosAndRot()} - snapshotting {@code xo/yo/zo} - then
 * {@code entity.tick()}, which is where AI/goal movement ({@code LivingEntity.aiStep()}) actually runs. The
 * hitbox and every other vanilla-interpolated visual read {@code xo} and the post-tick position, so this
 * mixin samples the entity in that exact same window, right after {@code entity.tick()} returns. Injecting
 * into {@code Entity.tick()} itself (its {@code TAIL}) fires too early: for a {@code LivingEntity}/{@code Mob},
 * {@code super.tick()} runs at the very start of the override, before {@code aiStep()} moves the entity, so
 * every retained-engine sample would carry last tick's position - a full tick behind the hitbox.
 *
 * <p>{@code ClientLevel} only ever holds the client-side copy of an entity, so no {@code isClientSide()}
 * check is needed here (unlike {@link EntityRemovalLifecycleMixin}, which also runs for the server-side
 * copy under an integrated server).
 */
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
