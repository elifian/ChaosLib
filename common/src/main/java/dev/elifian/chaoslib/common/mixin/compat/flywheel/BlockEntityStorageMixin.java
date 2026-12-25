//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.mixin.compat.flywheel;

import dev.elifian.chaoslib.common.compat.flywheel.hook.BlockEntityStorageHooks;
import dev.engine_room.flywheel.impl.visualization.storage.BlockEntityStorage;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlockEntityStorage.class, remap = false)
abstract class BlockEntityStorageMixin {
    // By name: Fabric runs Flywheel with intermediary names in the descriptor. The first match is the real method,
    // ahead of its willAccept(Object) bridge.
    @Inject(method = "willAccept", at = @At("HEAD"), cancellable = true, remap = false)
    private void chaoslib$leaveDrawnToChaosLib(BlockEntity blockEntity, CallbackInfoReturnable<Boolean> info) {
        if (BlockEntityStorageHooks.drawnByChaosLib(blockEntity)) info.setReturnValue(false);
    }
}
