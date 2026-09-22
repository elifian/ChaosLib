package dev.elifian.chaoslib.mixin.engine.client;

import dev.elifian.chaoslib.engine.hook.ClientLevelBlockUpdateHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Invalidates the retained render index from the authoritative client-world mutation path.
 *
 * <p>This has to target the base {@code Level#setBlock}, not {@code ClientLevel#setBlock}: the real
 * network-driven update path is {@code ClientPacketListener.handleBlockUpdate} &rarr;
 * {@code ClientLevel.setServerVerifiedBlockState} &rarr; {@code super.setBlock(...)}, and a {@code super}
 * call resolves statically to {@code Level}'s own bytecode instead of dispatching back through
 * {@code ClientLevel}'s override. Mixing into {@code Level} still runs for every caller, client-predicted
 * or server-verified, because {@code super.setBlock(...)} executes this exact method body regardless of
 * which subclass called it.
 */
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
