package dev.elifian.chaoslib.common.mixin.multipart.server;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartEntityHooks;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartManagerStore;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartPartManager;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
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

    @WrapOperation(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<VoxelShape> appendMultipartCollisionShapes(Level world, Entity entity, AABB searchBox, Operation<List<VoxelShape>> original) {
        List<VoxelShape> vanillaShapes = original.call(world, entity, searchBox);
        return GeoMultipartEntityHooks.collectCollisionShapes(entity, searchBox, vanillaShapes);
    }

    // Alex's Caves cancels collide at HEAD and runs its own body, which skips the wrap above but still calls collideBoundingBox.
    @ModifyVariable(method = "collideBoundingBox(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/level/Level;Ljava/util/List;)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), argsOnly = true)
    private static List<VoxelShape> appendMultipartCollisionShapesForReplacedCollide(List<VoxelShape> shapes, @Local(argsOnly = true) @Nullable Entity entity, @Local(argsOnly = true) Vec3 movement, @Local(argsOnly = true) AABB box) {
        return GeoMultipartEntityHooks.collectMissingCollisionShapes(entity, box.expandTowards(movement), shapes);
    }

    // Wraps the call in move instead of collide's return, which a replaced collide never reaches.
    @WrapOperation(method = "move", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 walkUpMultipartSlope(Entity entity, Vec3 desiredMovement, Operation<Vec3> original) {
        return GeoMultipartEntityHooks.resolveSlopeAscent(entity, desiredMovement, original.call(entity, desiredMovement));
    }

    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void skipMultipartRootPush(Entity target, CallbackInfo ci) {
        if (GeoMultipartEntityHooks.shouldSkipRootPush((Entity) (Object) this, target)) ci.cancel();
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

    //#if MC < 1.21.1
    @WrapOperation(method = "canEnterPose", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean ignoreDefaultMultipartCollisionForPlayerPose(Level level, Entity entity, AABB box, Operation<Boolean> original) {
        Boolean result = GeoMultipartEntityHooks.noCollisionForPose((Entity) (Object) this, level, entity, box);
        return result != null ? result : original.call(level, entity, box);
    }
    //#endif

    //#if MC >= 1.21.1
    //$$ @WrapOperation(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;collectCandidateStepUpHeights(Lnet/minecraft/world/phys/AABB;Ljava/util/List;FF)[F"))
    //$$ private float[] excludeOrientedEnvelopesFromVanillaStepHeights(AABB box, List<VoxelShape> shapes, float maxStepHeight, float stepHeightToSkip, Operation<float[]> original) {
        //$$ return original.call(box, GeoMultipartEntityHooks.filterVanillaStepHeightShapes(shapes), maxStepHeight, stepHeightToSkip);
    //$$ }
    //#endif

//#if MC >= 26.3
    //$$ @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    //$$ private void dispatchVirtualMultipartUse(Player player, InteractionHand hand, Vec3 location, CallbackInfoReturnable<InteractionResult> cir) {
        //$$ Entity self = (Entity) (Object) this;
        //$$ GeoMultipartEntityHooks.interactAt(self, player, location, hand).or(() -> GeoMultipartEntityHooks.interact(self, player, hand)).ifPresent(cir::setReturnValue);
    //$$ }
//#else
    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void dispatchVirtualMultipartInteract(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        GeoMultipartEntityHooks.interact((Entity) (Object) this, player, hand).ifPresent(cir::setReturnValue);
    }

    @Inject(method = "interactAt", at = @At("HEAD"), cancellable = true)
    private void dispatchVirtualMultipartUse(Player player, Vec3 hitPos, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        GeoMultipartEntityHooks.interactAt((Entity) (Object) this, player, hitPos, hand).ifPresent(cir::setReturnValue);
    }
//#endif
}
