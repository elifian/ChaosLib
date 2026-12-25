package dev.elifian.chaoslib.common.mixin.engine.client;

import dev.elifian.chaoslib.common.api.block.ChaosBlockModels;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A hidden state draws no chunk model and, like a non-occluding block, culls no neighbour faces. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateModelMixin {
    @Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true)
    private void chaoslib$hideReplacedModel(CallbackInfoReturnable<RenderShape> info) {
        if (ChaosBlockModels.hidden((BlockState) (Object) this)) info.setReturnValue(RenderShape.INVISIBLE);
    }

    @Inject(method = "canOcclude", at = @At("HEAD"), cancellable = true)
    private void chaoslib$keepNeighbourFaces(CallbackInfoReturnable<Boolean> info) {
        if (ChaosBlockModels.hidden((BlockState) (Object) this)) info.setReturnValue(false);
    }

    /** Version-independent: 26.3 takes only the face, older versions the level and position too. */
    @Inject(method = "getFaceOcclusionShape", at = @At("HEAD"), cancellable = true)
    private void chaoslib$keepNeighbourFaceShapes(CallbackInfoReturnable<VoxelShape> info) {
        if (ChaosBlockModels.hidden((BlockState) (Object) this)) info.setReturnValue(Shapes.empty());
    }
}
