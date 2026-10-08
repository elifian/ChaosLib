package dev.elifian.chaoslib.common.engine.hook;

import dev.elifian.chaoslib.common.api.blockdata.network.BlockNetworks;
import org.jetbrains.annotations.Nullable;

public interface BlockNetworksHolder {
    @Nullable
    BlockNetworks chaoslib$blockNetworks();

    void chaoslib$setBlockNetworks(BlockNetworks networks);
}
