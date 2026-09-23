package dev.elifian.chaoslib.platform.fabric;

import dev.elifian.chaoslib.init.ChaosExampleRegistrations;
import dev.elifian.chaoslib.init.ChaosLibBootstrap;
import dev.elifian.chaoslib.api.blockdata.BlockDataContainer;
import dev.elifian.chaoslib.api.blockdata.BlockDataContainerBlock;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;

public final class ChaosLibFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ChaosLibBootstrap.init();
        ChaosExampleRegistrations.publish();
        // Block-data inventories have no block entity, so pipes reach them through this lookup instead.
        ItemStorage.SIDED.registerFallback((level, pos, state, blockEntity, side) -> {
            if (!(state.getBlock() instanceof BlockDataContainerBlock block)) {
                return null;
            }
            BlockDataContainer container = block.containerAt(level, pos);
            return container == null ? null : InventoryStorage.of(container, side);
        });
    }
}
