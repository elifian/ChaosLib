package dev.elifian.chaoslib.engine.hook;

import dev.elifian.chaoslib.api.blockdata.network.BlockNetworks;
import dev.elifian.chaoslib.engine.blockdata.BlockDataChunk;
import dev.elifian.chaoslib.engine.blockdata.BlockDataChunkHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;

/** Entry points used by the chunk block data mixins: chunk NBT (de)serialization, promotion and load. */
public final class ChunkBlockDataHooks {
    private ChunkBlockDataHooks() {
    }

    public static void write(ChunkAccess chunk, CompoundTag tag) {
        BlockDataChunk data = holder(chunk).chaoslib$blockData();
        if (data != null && !data.isEmpty()) {
            tag.put(BlockDataChunk.TAG, data.write());
        }
    }

    public static void read(ProtoChunk chunk, CompoundTag tag) {
        if (tag.contains(BlockDataChunk.TAG, Tag.TAG_COMPOUND)) {
            holder(chunk).chaoslib$setBlockData(BlockDataChunk.read(tag.getCompound(BlockDataChunk.TAG)));
        }
    }

    /** A generated or partially generated chunk becoming a full chunk keeps its block data. */
    public static void promote(ProtoChunk from, LevelChunk to) {
        holder(to).chaoslib$setBlockData(holder(from).chaoslib$blockData());
    }

    /** A full chunk joining its level hands its network nodes to the networks. */
    public static void loaded(LevelChunk chunk) {
        if (!(chunk.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockDataChunk data = holder(chunk).chaoslib$blockData();
        if (data != null) {
            BlockNetworks networks = BlockNetworks.of(level);
            data.forEachTrue(chunk.getPos(), BlockNetworks.NODE, networks::onNodeLoaded);
        }
    }

    private static BlockDataChunkHolder holder(ChunkAccess chunk) {
        return (BlockDataChunkHolder) (chunk instanceof ImposterProtoChunk imposter ? imposter.getWrapped() : chunk);
    }
}
