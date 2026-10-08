package dev.elifian.chaoslib.common.mixin.engine.server;

import dev.elifian.chaoslib.common.api.blockdata.BlockData;
import dev.elifian.chaoslib.common.engine.hook.LevelBlockDataHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayDeque;
import java.util.Deque;

@Mixin(Level.class)
abstract class LevelBlockDataMixin {
    @Unique
    private final Deque<Block> chaoslib$retainedOldBlocks = new ArrayDeque<>();

    @Inject(
            method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD")
    )
    private void chaoslib$captureOldBlock(BlockPos pos, BlockState state, int flags, int recursionLeft,
            CallbackInfoReturnable<Boolean> info) {
        LevelBlockDataHooks.captureOldBlock((Level) (Object) this, chaoslib$retainedOldBlocks, pos);
    }

    @Inject(
            method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("RETURN")
    )
    private void chaoslib$onBlockChanged(BlockPos pos, BlockState state, int flags, int recursionLeft,
            CallbackInfoReturnable<Boolean> info) {
        LevelBlockDataHooks.onBlockChanged((Level) (Object) this, chaoslib$retainedOldBlocks, pos, state,
                info.getReturnValue());
    }
}
