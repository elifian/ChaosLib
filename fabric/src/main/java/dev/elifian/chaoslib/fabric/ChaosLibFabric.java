package dev.elifian.chaoslib.fabric;

import dev.elifian.chaoslib.common.init.ChaosExampleRegistrations;
import dev.elifian.chaoslib.common.init.ChaosLibBootstrap;
import dev.elifian.chaoslib.common.api.blockdata.BlockDataContainer;
import dev.elifian.chaoslib.common.api.blockdata.BlockDataContainerBlock;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;

public final class ChaosLibFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ChaosLibBootstrap.init();
        ChaosExampleRegistrations.publish();
        ItemStorage.SIDED.registerFallback((level, pos, state, blockEntity, side) -> {
            if (!(state.getBlock() instanceof BlockDataContainerBlock block)) {
                return null;
            }
            BlockDataContainer container = block.containerAt(level, pos);
            return container == null ? null : InventoryStorage.of(container, side);
        });
    }
}
