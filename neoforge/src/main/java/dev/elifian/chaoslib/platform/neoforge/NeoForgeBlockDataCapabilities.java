package dev.elifian.chaoslib.platform.neoforge;

import dev.elifian.chaoslib.api.blockdata.BlockDataContainer;
import dev.elifian.chaoslib.api.blockdata.BlockDataContainerBlock;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;

import java.util.ArrayList;
import java.util.List;

/** Exposes block-data inventories as item handlers, so pipes find them without a block entity. */
final class NeoForgeBlockDataCapabilities {
    private NeoForgeBlockDataCapabilities() {
    }

    static void register(RegisterCapabilitiesEvent event) {
        List<Block> blocks = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof BlockDataContainerBlock) {
                blocks.add(block);
            }
        }
        if (blocks.isEmpty()) {
            return;
        }
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, blockEntity, side) -> {
            BlockDataContainer container = ((BlockDataContainerBlock) state.getBlock()).containerAt(level, pos);
            if (container == null) {
                return null;
            }
            return side == null ? new InvWrapper(container) : new SidedInvWrapper(container, side);
        }, blocks.toArray(new Block[0]));
    }
}
