package dev.elifian.chaoslib.engine.hook;

import dev.elifian.chaoslib.api.blockdata.network.BlockNetworks;
import org.jetbrains.annotations.Nullable;

/** Mixed into {@code ServerLevel}: the level owns its networks, so they are released with it. */
public interface BlockNetworksHolder {
    @Nullable
    BlockNetworks chaoslib$blockNetworks();

    void chaoslib$setBlockNetworks(BlockNetworks networks);
}
