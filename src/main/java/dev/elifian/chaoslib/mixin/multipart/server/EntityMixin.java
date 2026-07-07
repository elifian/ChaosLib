package dev.elifian.chaoslib.mixin.multipart.server;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartServerHitHelper;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartUseDispatcher;
import dev.elifian.chaoslib.multipart.runtime.GeoMultipartManagerStore;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(Entity.class)
abstract class EntityMixin {
    @WrapOperation(
            method = "adjustMovementForCollisions(Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;adjustMovementForCollisions(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Box;Lnet/minecraft/world/World;Ljava/util/List;)Lnet/minecraft/util/math/Vec3d;"
            )
    )
    private Vec3d applyMultipartObbCollisions(
            Entity entity,
            Vec3d movement,
            Box box,
            World world,
            List<VoxelShape> collisions,
            Operation<Vec3d> original
    ) {
        Vec3d resolvedMovement = original.call(entity, movement, box, world, collisions);
        return GeoMultipartServerHitHelper.adjustMovementForMultipartCollisions(world, entity, box, resolvedMovement);
    }

    @WrapOperation(
            method = "wouldPoseNotCollide",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/World;isSpaceEmpty(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Box;)Z"
            )
    )
    private boolean ignoreMultipartForPoseChecks(
            World world,
            Entity entity,
            Box box,
            Operation<Boolean> original
    ) {
        return GeoMultipartServerHitHelper.isVanillaSpaceEmpty(world, entity, box);
    }

    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void dispatchVirtualMultipartInteract(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        Entity self = (Entity) (Object) this;
        if (GeoMultipartUseDispatcher.isReentrant()
                || !(self instanceof LivingEntity livingEntity)
                || !(self instanceof GeoMultipartEntity)) {
            return;
        }

        GeoMultipartUseDispatcher.dispatch((LivingEntity & GeoMultipartEntity) livingEntity, player, hand)
                .ifPresent(cir::setReturnValue);
    }

    @Inject(method = "interactAt", at = @At("HEAD"), cancellable = true)
    private void dispatchVirtualMultipartUse(PlayerEntity player, Vec3d hitPos, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        Entity self = (Entity) (Object) this;
        if (GeoMultipartUseDispatcher.isReentrant()
                || !(self instanceof LivingEntity livingEntity)
                || !(self instanceof GeoMultipartEntity)) {
            return;
        }

        GeoMultipartUseDispatcher.dispatch((LivingEntity & GeoMultipartEntity) livingEntity, player, hand, hitPos)
                .ifPresent(cir::setReturnValue);
    }

    @Inject(method = "setId", at = @At("TAIL"))
    private void assignMultipartPartIds(int id, CallbackInfo ci) {
        if ((Object) this instanceof GeoMultipartEntity multipart) {
            multipart.assignMultipartPartIds(id);
        }
    }

    @Inject(method = "onRemoved", at = @At("TAIL"))
    private void cleanupMultipartManager(CallbackInfo ci) {
        if ((Object) this instanceof GeoMultipartEntity multipart) {
            GeoMultipartManagerStore.remove(multipart);
        }
    }
}
