package dev.elifian.chaoslib.common.mixin.engine.server;

import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// On the state rather than the block, so blocks that override getShape or use (lectern, bell) are covered too.
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class HitboxBlockStateMixin {
    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("HEAD"), cancellable = true)
    private void chaoslib$hitboxCollision(BlockGetter level, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> result) {
        VoxelShape shape = ChaosBlockHitboxes.collisionShape((BlockState) (Object) this, level, pos, context);
        if (shape != null) result.setReturnValue(shape);
    }

    @Inject(method = "getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("HEAD"), cancellable = true)
    private void chaoslib$hitboxOutline(BlockGetter level, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> result) {
        VoxelShape shape = ChaosBlockHitboxes.outlineShape((BlockState) (Object) this, level, pos);
        if (shape != null) result.setReturnValue(shape);
    }

    // 1.21.1 calls useWithoutItem only for the main hand.
//#if MC >= 1.21.1
    //$$ @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
    //$$ private void chaoslib$hitboxUse(Level level, Player player, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> result) {
        //$$ InteractionResult outcome = ChaosBlockHitboxes.use((BlockState) (Object) this, level, player, InteractionHand.MAIN_HAND, hit);
        //$$ if (outcome != null) result.setReturnValue(outcome);
    //$$ }
//#else
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void chaoslib$hitboxUse(Level level, Player player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> result) {
        InteractionResult outcome = ChaosBlockHitboxes.use((BlockState) (Object) this, level, player, hand, hit);
        if (outcome != null) result.setReturnValue(outcome);
    }
//#endif
}
