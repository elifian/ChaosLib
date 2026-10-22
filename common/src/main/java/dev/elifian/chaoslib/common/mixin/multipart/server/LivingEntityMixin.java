package dev.elifian.chaoslib.common.mixin.multipart.server;

import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartEntityHooks;
//#if MC >= 26.3
//$$ import net.minecraft.server.level.ServerLevel;
//#endif
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void multipartTickStart(CallbackInfo ci) {
        GeoMultipartEntityHooks.tickStart((LivingEntity) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void multipartTickEnd(CallbackInfo ci) {
        GeoMultipartEntityHooks.tickEnd((LivingEntity) (Object) this);
    }

//#if MC >= 26.3
    //$$ @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    //$$ private void dispatchVirtualMultipartDamage(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
//#else
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void dispatchVirtualMultipartDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
//#endif
        GeoMultipartEntityHooks.hurt((LivingEntity) (Object) this, source, amount).ifPresent(cir::setReturnValue);
    }
}
