package dev.elifian.chaoslib.common.mixin.engine.server;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlockInteraction;
import dev.elifian.chaoslib.common.api.event.ChaosRetainedEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//#if MC < 1.21.1
//$$ import net.minecraft.world.InteractionHand;
//#endif

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class RetainedBlockUseMixin {
    //#if MC >= 1.21.1
    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
    private void chaoslib$firePartUse(Level level, Player player, BlockHitResult hit,
            CallbackInfoReturnable<InteractionResult> result) {
    //#else
    //$$ @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    //$$ private void chaoslib$firePartUse(Level level, Player player, InteractionHand hand, BlockHitResult hit,
            //$$ CallbackInfoReturnable<InteractionResult> result) {
    //#endif
        BlockState state = (BlockState) (Object) this;
        if (!ChaosRetainedEvents.hasPartUseListeners() || !(state.getBlock() instanceof ChaosRetainedBlock block)) {
            return;
        }
        String part = ChaosRetainedBlockInteraction.resolvePart(block, state, hit).orElse(null);
        InteractionResult outcome = ChaosRetainedEvents.firePartUse(level, hit.getBlockPos(), state, player, part, hit);
        if (outcome != InteractionResult.PASS) {
            result.setReturnValue(outcome);
        }
    }
}
