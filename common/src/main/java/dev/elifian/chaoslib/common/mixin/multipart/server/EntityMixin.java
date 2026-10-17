package dev.elifian.chaoslib.common.mixin.multipart.server;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartEntityHooks;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartManagerStore;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartPartManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(Entity.class)
abstract class EntityMixin implements GeoMultipartManagerStore.ManagedEntity {
    @Unique
    private GeoMultipartPartManager<?> chaoslib$multipartManager;

    @Override
    public GeoMultipartPartManager<?> chaoslib$multipartManager() {
        return this.chaoslib$multipartManager;
    }

    @Override
    public void chaoslib$setMultipartManager(GeoMultipartPartManager<?> manager) {
        this.chaoslib$multipartManager = manager;
    }

    //#if MC < 1.21.1
    //$$ @WrapOperation(
            //$$ method = "canEnterPose",
            //$$ at = @At(value = "INVOKE",
                    //$$ target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/entity/Entity" +
                    //$$ ";Lnet/minecraft/world/phys/AABB;)Z")
    //$$ )
    //$$ private boolean ignoreDefaultMultipartCollisionForPlayerPose(
            //$$ Level level,
            //$$ Entity entity,
            //$$ AABB box,
            //$$ Operation<Boolean> original
    //$$ ) {
        //$$ Boolean result = GeoMultipartEntityHooks.noCollisionForPose((Entity) (Object) this, level, entity, box);
        //$$ return result != null ? result : original.call(level, entity, box);
    //$$ }
    //#endif

    @WrapOperation(
            method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity" +
                    ";Lnet/minecraft/world/phys/AABB;)Ljava/util/List;")
    )
    private List<VoxelShape> appendMultipartCollisionShapes(
            Level world,
            Entity entity,
            AABB searchBox,
            Operation<List<VoxelShape>> original
    ) {
        List<VoxelShape> vanillaShapes = original.call(world, entity, searchBox);
        return GeoMultipartEntityHooks.collectCollisionShapes(entity, searchBox, vanillaShapes);
    }

    //#if MC >= 1.21.1
    @WrapOperation(
            method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;collectCandidateStepUpHeights(Lnet/minecraft/world" +
                    "/phys/AABB;Ljava/util/List;FF)[F")
    )
    private float[] excludeOrientedEnvelopesFromVanillaStepHeights(
            AABB box,
            List<VoxelShape> shapes,
            float maxStepHeight,
            float stepHeightToSkip,
            Operation<float[]> original
    ) {
        return original.call(box, GeoMultipartEntityHooks.filterVanillaStepHeightShapes(shapes), maxStepHeight, stepHeightToSkip);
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
    private void dispatchVirtualMultipartInteract(
            Player player,
            InteractionHand hand,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        GeoMultipartEntityHooks.interact((Entity) (Object) this, player, hand).ifPresent(cir::setReturnValue);
    }

    @Inject(method = "interactAt", at = @At("HEAD"), cancellable = true)
    private void dispatchVirtualMultipartUse(
            Player player,
            Vec3 hitPos,
            InteractionHand hand,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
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

    @Inject(method = "setRemoved", at = @At("TAIL"))
    private void cleanupMultipartManager(Entity.RemovalReason reason, CallbackInfo ci) {
        GeoMultipartEntityHooks.onRemoved((Entity) (Object) this);
    }

    @Inject(method = "setPosRaw", at = @At("TAIL"))
    private void trackMultipartSection(double x, double y, double z, CallbackInfo ci) {
        GeoMultipartEntityHooks.onMoved((Entity) (Object) this, x, y, z);
    }
}
