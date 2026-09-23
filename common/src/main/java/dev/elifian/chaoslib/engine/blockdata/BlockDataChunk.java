package dev.elifian.chaoslib.engine.blockdata;

import dev.elifian.chaoslib.api.blockdata.DataKey;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.function.LongConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

/**
 * Block data of one chunk, keyed by section Y. Lives on the chunk itself, so it is loaded, unloaded and saved
 * together with that chunk's own region-file entry.
 */
public final class BlockDataChunk {
    /** Key of this data inside the chunk's NBT. */
    public static final String TAG = "chaoslib:block_data";

    private final Int2ObjectOpenHashMap<BlockDataSection> sections = new Int2ObjectOpenHashMap<>();

    /** Existing section data, or {@code null} if this section holds no block data. */
    @Nullable
    public BlockDataSection sectionIfPresent(int sectionY) {
        return this.sections.get(sectionY);
    }

    public BlockDataSection sectionOrCreate(int sectionY) {
        BlockDataSection section = this.sections.get(sectionY);
        if (section == null) {
            section = new BlockDataSection();
            this.sections.put(sectionY, section);
        }
        return section;
    }

    /** Drops a section once it holds no data, so empty sections cost nothing to keep or save. */
    public void evictIfEmpty(int sectionY) {
        BlockDataSection section = this.sections.get(sectionY);
        if (section != null && section.isEmpty()) {
            this.sections.remove(sectionY);
        }
    }

    /** Adopts {@code section} unless this chunk already has data there; used by the legacy migration. */
    public void adopt(int sectionY, BlockDataSection section) {
        if (!section.isEmpty()) {
            this.sections.putIfAbsent(sectionY, section);
        }
    }

    public boolean isEmpty() {
        for (BlockDataSection section : this.sections.values()) {
            if (!section.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Calls {@code action} with the packed {@code BlockPos} of every position in this chunk where {@code key} is set. */
    public void forEachTrue(ChunkPos chunk, DataKey<Boolean> key, LongConsumer action) {
        int originX = chunk.getMinBlockX();
        int originZ = chunk.getMinBlockZ();
        for (Int2ObjectMap.Entry<BlockDataSection> entry : this.sections.int2ObjectEntrySet()) {
            int originY = SectionPos.sectionToBlockCoord(entry.getIntKey());
            entry.getValue().forEachTrue(key, local -> action.accept(BlockPos.asLong(
                    originX + (local & 0xF), originY + ((local >> 8) & 0xF), originZ + ((local >> 4) & 0xF))));
        }
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        for (Int2ObjectMap.Entry<BlockDataSection> entry : this.sections.int2ObjectEntrySet()) {
            if (!entry.getValue().isEmpty()) {
                tag.put(Integer.toString(entry.getIntKey()), entry.getValue().write());
            }
        }
        return tag;
    }

    public static BlockDataChunk read(CompoundTag tag) {
        BlockDataChunk chunk = new BlockDataChunk();
        for (String key : tag.getAllKeys()) {
            if (tag.contains(key, Tag.TAG_COMPOUND)) {
                chunk.adopt(Integer.parseInt(key), BlockDataSection.read(tag.getCompound(key)));
            }
        }
        return chunk;
    }
}
