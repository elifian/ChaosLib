package dev.elifian.chaoslib.common.engine.hook;

import dev.elifian.chaoslib.common.engine.ChaosEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class ClientLevelBlockUpdateHooks {
    private ClientLevelBlockUpdateHooks() {
    }

    public static void markChangedSection(Level level, BlockPos pos, @Nullable Boolean changed) {
        if (level.isClientSide() && Boolean.TRUE.equals(changed)) {
            ChaosEngine.markBlockChanged(pos.getX(), pos.getY(), pos.getZ());
        }
    }
}
