package dev.elifian.chaoslib.common.mixin.engine.server;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//#if MC >= 26.3
//$$ import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
//#else
import net.minecraft.world.entity.projectile.AbstractArrow;
//#endif

/** Lets arrows and tridents, which clip their move themselves, land on block parts reaching out of their cell. */
@Mixin(AbstractArrow.class)
abstract class HitboxArrowClipMixin {
//#if MC >= 26.3
    //$$ @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;clipIncludingBorder(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    //$$ private BlockHitResult chaoslib$clipParts(Level level, ClipContext context, Operation<BlockHitResult> original) {
        //$$ return ChaosBlockHitboxes.projectileClip(level, context, original.call(level, context));
    //$$ }
//#else
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult chaoslib$clipParts(Level level, ClipContext context, Operation<BlockHitResult> original) {
        return ChaosBlockHitboxes.projectileClip(level, context, original.call(level, context));
    }
//#endif
}
