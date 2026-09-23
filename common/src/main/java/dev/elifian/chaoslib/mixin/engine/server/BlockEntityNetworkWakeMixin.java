package dev.elifian.chaoslib.mixin.engine.server;

import dev.elifian.chaoslib.engine.hook.BlockDataTickHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets sleeping block networks react to vanilla and modded containers next to them changing. */
@Mixin(BlockEntity.class)
abstract class BlockEntityNetworkWakeMixin {
    @Shadow
    protected Level level;

    @Shadow
    @Final
    protected BlockPos worldPosition;

    @Inject(method = "setChanged()V", at = @At("TAIL"))
    private void chaoslib$wakeNetworks(CallbackInfo info) {
        BlockDataTickHooks.onBlockEntityChanged(level, worldPosition);
    }
}
