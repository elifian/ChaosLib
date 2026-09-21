package dev.elifian.chaoslib.mixin.engine.server;

import dev.elifian.chaoslib.api.volume.VolumeData;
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

/**
 * Wipes {@link VolumeData} at a position when the block occupying it actually changes identity, from the
 * single choke point every placement/removal path funnels through: {@code removeBlock} itself delegates to
 * {@code setBlock} in vanilla, so one hook covers both.
 *
 * <p>Mixed into {@link Level} (not {@link ServerLevel}) because that's where {@code setBlock} is declared;
 * the {@link ServerLevel} guard below keeps this a no-op on the client, where {@code VolumeData} has no
 * backing storage. A same-block state mutation (e.g. toggling a blockstate property) must <em>not</em> clear
 * volume data, so the old block is captured at method entry and compared against the new one at return; a
 * small stack (rather than a single field) keeps this correct across whatever reentrant {@code setBlock}
 * calls vanilla or other mods may trigger while this call is still on the stack.
 */
@Mixin(Level.class)
abstract class LevelVolumeDataMixin {
    @Unique
    private final ArrayDeque<Block> chaoslib$volumeOldBlocks = new ArrayDeque<>();

    @Inject(
            method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD")
    )
    private void chaoslib$captureOldBlock(
            BlockPos pos,
            BlockState state,
            int flags,
            int recursionLeft,
            CallbackInfoReturnable<Boolean> info
    ) {
        chaoslib$volumeOldBlocks.push(((Level) (Object) this).getBlockState(pos).getBlock());
    }

    @Inject(
            method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("RETURN")
    )
    private void chaoslib$invalidateOnBlockChanged(
            BlockPos pos,
            BlockState state,
            int flags,
            int recursionLeft,
            CallbackInfoReturnable<Boolean> info
    ) {
        Block oldBlock = chaoslib$volumeOldBlocks.pop();
        if (Boolean.TRUE.equals(info.getReturnValue())
                && oldBlock != state.getBlock()
                && (Level) (Object) this instanceof ServerLevel serverLevel) {
            VolumeData.onBlockIdentityChanged(serverLevel, pos);
        }
    }
}
