package dev.elifian.chaoslib.common.mixin.engine.server;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.class)
abstract class RetainedBlockCollisionShapeMixin {
    @Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
    private void replaceAnimatedRetainedCollision(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context,
            CallbackInfoReturnable<VoxelShape> result) {
        if (state.getBlock() instanceof ChaosRetainedBlock retained && retained.hasAnimatedCollision(state)) {
            result.setReturnValue(Shapes.empty());
        }
    }
}
