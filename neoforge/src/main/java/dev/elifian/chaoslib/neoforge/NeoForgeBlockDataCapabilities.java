package dev.elifian.chaoslib.neoforge;

import dev.elifian.chaoslib.common.api.blockdata.BlockDataContainer;
import dev.elifian.chaoslib.common.api.blockdata.BlockDataContainerBlock;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
//#if MC >= 26.3
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
//#else
//$$ import net.neoforged.neoforge.items.wrapper.InvWrapper;
//$$ import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
//#endif

import java.util.ArrayList;
import java.util.List;

final class NeoForgeBlockDataCapabilities {
    private NeoForgeBlockDataCapabilities() {
    }

    static void register(RegisterCapabilitiesEvent event) {
        List<Block> blocks = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof BlockDataContainerBlock) blocks.add(block);
        }
        if (blocks.isEmpty()) return;
//#if MC >= 26.3
        event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, blockEntity, side) -> {
//#else
        //$$ event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, blockEntity, side) -> {
//#endif
            BlockDataContainer container = ((BlockDataContainerBlock) state.getBlock()).containerAt(level, pos);
            if (container == null) return null;
//#if MC >= 26.3
            return new WorldlyContainerWrapper(container, side);
//#else
            //$$ return side == null ? new InvWrapper(container) : new SidedInvWrapper(container, side);
//#endif
        }, blocks.toArray(new Block[0]));
    }
}
