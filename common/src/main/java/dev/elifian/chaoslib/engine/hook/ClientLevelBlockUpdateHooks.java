package dev.elifian.chaoslib.engine.hook;

import dev.elifian.chaoslib.engine.ChaosEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Entry points used by the client block update mixin, so every injection stays a single call.
 */
public final class ClientLevelBlockUpdateHooks {
    private ClientLevelBlockUpdateHooks() {
    }

    /**
     * Invalidates the retained render index for a block the client world actually changed.
     *
     * <p>The client-side check keeps this a no-op on {@code ServerLevel}.
     */
    public static void markChangedSection(Level level, BlockPos pos, @Nullable Boolean changed) {
        if (level.isClientSide() && Boolean.TRUE.equals(changed)) {
            ChaosEngine.markBlockChanged(pos.getX(), pos.getY(), pos.getZ());
        }
    }
}
