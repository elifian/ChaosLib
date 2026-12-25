package dev.elifian.chaoslib.common.mixin.engine.server;

import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Projectile.class)
abstract class HitboxProjectileMixin {
    @Inject(method = "onHitBlock", at = @At("HEAD"))
    private void chaoslib$hitboxPartHit(BlockHitResult hit, CallbackInfo info) {
        ChaosBlockHitboxes.projectileHit((Projectile) (Object) this, hit);
    }
}
