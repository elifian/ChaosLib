package dev.elifian.chaoslib.mixin.engine.server;

import dev.elifian.chaoslib.api.blockdata.BlockData;
import dev.elifian.chaoslib.engine.hook.LevelBlockDataHooks;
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

/**
 * Wipes {@link BlockData} at a position when the block occupying it actually changes identity, from the
 * single choke point every placement/removal path funnels through: {@code removeBlock} itself delegates to
 * {@code setBlock} in vanilla, so one hook covers both.
 *
 * <p>Mixed into {@link Level} (not {@link ServerLevel}) because that's where {@code setBlock} is declared;
 * the {@link ServerLevel} guard in the hook keeps this a no-op on the client, where {@code BlockData} has no
 * backing storage.
 */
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
    private void chaoslib$invalidateOnBlockChanged(BlockPos pos, BlockState state, int flags, int recursionLeft,
            CallbackInfoReturnable<Boolean> info) {
        LevelBlockDataHooks.invalidateOnBlockChanged((Level) (Object) this, chaoslib$retainedOldBlocks, pos, state,
                info.getReturnValue());
    }
}
