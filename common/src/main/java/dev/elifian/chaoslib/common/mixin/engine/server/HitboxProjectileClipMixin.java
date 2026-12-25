package dev.elifian.chaoslib.common.mixin.engine.server;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets thrown projectiles and fireballs land on block parts, including parts reaching out of their cell. */
@Mixin(ProjectileUtil.class)
abstract class HitboxProjectileClipMixin {
//#if MC >= 26.3
    //$$ @WrapOperation(method = {"getHitResult", "getHitEntitiesAlong"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;clipIncludingBorder(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    //$$ private static BlockHitResult chaoslib$clipParts(Level level, ClipContext context, Operation<BlockHitResult> original) {
        //$$ return ChaosBlockHitboxes.projectileClip(level, context, original.call(level, context));
    //$$ }
//#else
    @WrapOperation(method = "getHitResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private static BlockHitResult chaoslib$clipParts(Level level, ClipContext context, Operation<BlockHitResult> original) {
        return ChaosBlockHitboxes.projectileClip(level, context, original.call(level, context));
    }
//#endif
}
