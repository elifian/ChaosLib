package dev.elifian.chaoslib.common.mixin.multipart.server;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartEntityHooks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class PlayerEntityMixin {
    //#if MC >= 1.21.1
    @WrapOperation(
            method = "canPlayerFitWithinBlocksAndEntitiesWhen",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/entity/Entity;Lnet" +
                    "/minecraft/world/phys/AABB;)Z")
    )
    private boolean ignoreDefaultMultipartCollisionWhenSelectingPose(
            Level level,
            Entity entity,
            AABB box,
            Operation<Boolean> original
    ) {
        return GeoMultipartEntityHooks.noCollisionForPlayerPose(level, entity, box);
    }
    //#endif

    @Inject(method = "attack", at = @At("HEAD"))
    private void captureMultipartAttackStrength(Entity target, CallbackInfo ci) {
        GeoMultipartEntityHooks.beginAttack((Player) (Object) this);
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void releaseMultipartAttackStrength(Entity target, CallbackInfo ci) {
        GeoMultipartEntityHooks.endAttack();
    }

    @Inject(method = "maybeBackOffFromEdge", at = @At("RETURN"), cancellable = true)
    private void clipMultipartSneakEdges(Vec3 movement, MoverType type, CallbackInfoReturnable<Vec3> cir) {
        cir.setReturnValue(GeoMultipartEntityHooks.backOffFromEdge((Player) (Object) this, cir.getReturnValue()));
    }
}
