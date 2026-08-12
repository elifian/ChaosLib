package dev.elifian.chaoslib.mixin.multipart.server;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.elifian.chaoslib.multipart.hook.GeoMultipartEntityHooks;
import dev.elifian.chaoslib.multipart.collision.GeoOrientedVoxelShape;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(Entity.class)
abstract class EntityMixin {
    //#if MC < 1.21.1
    //$$ @WrapOperation(
    //$$         method = "canEnterPose",
    //$$         at = @At(
    //$$                 value = "INVOKE",
    //$$                 target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z"
    //$$         )
    //$$ )
    //$$ private boolean ignoreDefaultMultipartCollisionForPlayerPose(
    //$$         Level level,
    //$$         Entity entity,
    //$$         AABB box,
    //$$         Operation<Boolean> original
    //$$ ) {
    //$$     if ((Object) this instanceof Player) {
    //$$         return GeoMultipartEntityHooks.noCollisionForPlayerPose(level, entity, box);
    //$$     }
    //$$     return original.call(level, entity, box);
    //$$ }
    //#endif

    @WrapOperation(
            method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"
            )
    )
    private List<VoxelShape> appendMultipartCollisionShapes(
            Level world,
            Entity entity,
            AABB searchBox,
            Operation<List<VoxelShape>> original
    ) {
        return GeoMultipartEntityHooks.collectCollisionShapes(entity, searchBox, original.call(world, entity, searchBox));
    }

    //#if MC >= 1.21.1
    /**
     * Vanilla 1.21 derives step heights from every shape's Y coordinates. An oriented multipart shape
     * can only expose its axis-aligned envelope there, so feeding it into that calculation turns the
     * envelope's top into a fake step and lifts entities beside a rotated part. Multipart slopes are
     * handled from their real OBB faces instead.
     */
    @ModifyArg(
            method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;collectCandidateStepUpHeights(Lnet/minecraft/world/phys/AABB;Ljava/util/List;FF)[F"
            ),
            index = 1
    )
    private List<VoxelShape> excludeOrientedEnvelopesFromVanillaStepHeights(List<VoxelShape> shapes) {
        int firstOriented = -1;
        for (int index = 0; index < shapes.size(); index++) {
            if (shapes.get(index) instanceof GeoOrientedVoxelShape) {
                firstOriented = index;
                break;
            }
        }
        if (firstOriented < 0) {
            return shapes;
        }

        ArrayList<VoxelShape> filtered = new ArrayList<>(shapes.size() - 1);
        filtered.addAll(shapes.subList(0, firstOriented));
        for (int index = firstOriented + 1; index < shapes.size(); index++) {
            VoxelShape shape = shapes.get(index);
            if (!(shape instanceof GeoOrientedVoxelShape)) {
                filtered.add(shape);
            }
        }
        return filtered;
    }
    //#endif

    @ModifyReturnValue(
            method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN")
    )
    private Vec3 walkUpMultipartSlope(Vec3 resolvedMovement, Vec3 desiredMovement) {
        return GeoMultipartEntityHooks.resolveSlopeAscent((Entity) (Object) this, desiredMovement, resolvedMovement);
    }

    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void dispatchVirtualMultipartInteract(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        GeoMultipartEntityHooks.interact((Entity) (Object) this, player, hand).ifPresent(cir::setReturnValue);
    }

    @Inject(method = "interactAt", at = @At("HEAD"), cancellable = true)
    private void dispatchVirtualMultipartUse(Player player, Vec3 hitPos, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        GeoMultipartEntityHooks.interactAt((Entity) (Object) this, player, hitPos, hand).ifPresent(cir::setReturnValue);
    }

    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void skipMultipartRootPush(Entity target, CallbackInfo ci) {
        if (GeoMultipartEntityHooks.shouldSkipRootPush((Entity) (Object) this, target)) {
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void multipartTickStart(CallbackInfo ci) {
        GeoMultipartEntityHooks.tickStartNonLiving((Entity) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void multipartTickEnd(CallbackInfo ci) {
        GeoMultipartEntityHooks.tickEndNonLiving((Entity) (Object) this);
    }

    @Inject(method = "setId", at = @At("TAIL"))
    private void assignMultipartPartIds(int id, CallbackInfo ci) {
        GeoMultipartEntityHooks.assignPartIds((Entity) (Object) this, id);
    }

    @Inject(method = "onClientRemoval", at = @At("TAIL"))
    private void cleanupMultipartManager(CallbackInfo ci) {
        GeoMultipartEntityHooks.onClientRemoval((Entity) (Object) this);
    }
}
