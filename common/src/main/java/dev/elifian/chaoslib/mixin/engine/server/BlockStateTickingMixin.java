package dev.elifian.chaoslib.mixin.engine.server;

import dev.elifian.chaoslib.engine.hook.BlockDataTickHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Routes scheduled ticks of {@code BlockDataTickingBlock}s to {@code tickData}. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateTickingMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void chaoslib$tickData(ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo info) {
        if (BlockDataTickHooks.runScheduledTick((BlockState) (Object) this, level, pos)) {
            info.cancel();
        }
    }
}
