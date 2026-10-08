package dev.elifian.chaoslib.common.mixin.engine.client;

import dev.elifian.chaoslib.common.engine.hook.ClientLevelBlockUpdateHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class ClientLevelBlockUpdateMixin {
    @Inject(
            method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("RETURN")
    )
    private void chaoslib$markChangedSection(BlockPos pos, BlockState state, int flags, int recursionLeft,
            CallbackInfoReturnable<Boolean> info) {
        ClientLevelBlockUpdateHooks.markChangedSection((Level) (Object) this, pos, info.getReturnValue());
    }
}
