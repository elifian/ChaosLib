//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.compat.flywheel.hook;

import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityFluids;
import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.world.level.block.entity.BlockEntity;

@ClientOnly
public final class BlockEntityStorageHooks {
    private BlockEntityStorageHooks() {
    }

    /** Whether Flywheel must leave the block entity alone because ChaosLib draws it; asked from chunk builder threads. */
    public static boolean drawnByChaosLib(BlockEntity blockEntity) {
        return ChaosBlockEntityVisual.draws(blockEntity) || ChaosBlockEntityFluids.draws(blockEntity);
    }
}
