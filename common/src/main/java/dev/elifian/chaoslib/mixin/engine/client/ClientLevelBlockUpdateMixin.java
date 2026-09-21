package dev.elifian.chaoslib.mixin.engine.client;

import dev.elifian.chaoslib.engine.ChaosEngine;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Invalidates retained volume data from the authoritative client-world mutation path.
 *
 * <p>{@code LevelRenderer#setBlockDirty} is conditional on vanilla model equality and can be bypassed by
 * bulk packet updates. {@code ClientLevel#setBlock} receives both paths, while the section set deduplicates
 * thousands of positions from commands such as {@code /fill} into one rescan.
 */
@Mixin(ClientLevel.class)
abstract class ClientLevelBlockUpdateMixin {
    @Inject(method = "setBlock", at = @At("RETURN"))
    private void chaoslib$markChangedSection(
            BlockPos pos,
            BlockState state,
            int flags,
            int recursionLeft,
            CallbackInfoReturnable<Boolean> info
    ) {
        if (Boolean.TRUE.equals(info.getReturnValue())) {
            ChaosEngine.markBlockChanged(pos.getX(), pos.getY(), pos.getZ());
        }
    }
}
