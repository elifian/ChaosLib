package dev.elifian.chaoslib.common.mixin.multipart.server;

import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartProjectileHooks;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
//#if MC >= 26.3
//$$ import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
//#else
import net.minecraft.world.entity.projectile.AbstractArrow;
//#endif
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractArrow.class)
abstract class PersistentProjectileEntityMixin {
    @Final
    @Shadow
    private IntOpenHashSet piercingIgnoreEntityIds;

    @Inject(method = "findHitEntity", at = @At("RETURN"), cancellable = true)
    private void appendMultipartEntityCollision(Vec3 from, Vec3 to, CallbackInfoReturnable<EntityHitResult> cir) {
        cir.setReturnValue(GeoMultipartProjectileHooks.mergeArrowHitResult((AbstractArrow) (Object) this, from, to, cir.getReturnValue(), this.piercingIgnoreEntityIds));
    }
}
