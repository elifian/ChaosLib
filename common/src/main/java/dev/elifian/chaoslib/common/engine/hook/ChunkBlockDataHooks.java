package dev.elifian.chaoslib.common.engine.hook;

import dev.elifian.chaoslib.common.api.blockdata.network.BlockNetworks;
import dev.elifian.chaoslib.common.engine.blockdata.BlockDataChunk;
import dev.elifian.chaoslib.common.engine.blockdata.BlockDataChunkHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
//#if MC >= 26.3
//$$ import org.jetbrains.annotations.Nullable;
//#endif

public final class ChunkBlockDataHooks {
    private ChunkBlockDataHooks() {
    }

//#if MC >= 26.3
    //$$ @Nullable
    //$$ public static CompoundTag snapshot(ChunkAccess chunk) {
        //$$ BlockDataChunk data = holder(chunk).chaoslib$blockData();
        //$$ return data == null || data.isEmpty() ? null : data.write();
    //$$ }
//$$
    //$$ public static void write(@Nullable CompoundTag blockData, CompoundTag tag) {
        //$$ if (blockData != null) {
            //$$ tag.put(BlockDataChunk.TAG, blockData);
        //$$ }
    //$$ }
//$$
    //$$ @Nullable
    //$$ public static CompoundTag saved(CompoundTag tag) {
        //$$ return tag.get(BlockDataChunk.TAG) instanceof CompoundTag blockData ? blockData : null;
    //$$ }
//$$
    //$$ public static void read(ProtoChunk chunk, @Nullable CompoundTag blockData) {
        //$$ if (blockData != null) holder(chunk).chaoslib$setBlockData(BlockDataChunk.read(blockData));
    //$$ }
//#else
    public static void write(ChunkAccess chunk, CompoundTag tag) {
        BlockDataChunk data = holder(chunk).chaoslib$blockData();
        if (data != null && !data.isEmpty()) tag.put(BlockDataChunk.TAG, data.write());
    }

    public static void read(ProtoChunk chunk, CompoundTag tag) {
        if (tag.contains(BlockDataChunk.TAG, Tag.TAG_COMPOUND)) {
            holder(chunk).chaoslib$setBlockData(BlockDataChunk.read(tag.getCompound(BlockDataChunk.TAG)));
        }
    }
//#endif

    public static void promote(ProtoChunk from, LevelChunk to) {
        holder(to).chaoslib$setBlockData(holder(from).chaoslib$blockData());
    }

    public static void loaded(LevelChunk chunk) {
        if (!(chunk.getLevel() instanceof ServerLevel level)) return;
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
