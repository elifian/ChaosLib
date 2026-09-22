package dev.elifian.chaoslib.engine.blockdata;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Per-{@link ServerLevel} owner of every {@link BlockDataSection}, keyed by {@code SectionPos#asLong}.
 *
 * <p>Piggybacks on vanilla's {@link SavedData}/{@code DimensionDataStorage} machinery for persistence
 * (one file per level, same mechanism used by map data, raid data, etc.) instead of a bespoke chunk-NBT hook:
 * sections are loaded/saved together as a single document, which keeps the format simple and avoids having to
 * intercept every chunk (de)serialization path on every loader.
 */
public final class BlockDataStorage extends SavedData {
    private static final String ID = "chaoslib_retained_data";
    private static final String SECTIONS_TAG = "sections";

    private final Long2ObjectOpenHashMap<BlockDataSection> sections = new Long2ObjectOpenHashMap<>();

    public static BlockDataStorage get(ServerLevel level) {
        //#if MC >= 1.21.1
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<BlockDataStorage>(BlockDataStorage::new, (tag, registries) -> load(tag), null), ID
        );
        //#else
        //$$ return level.getDataStorage().computeIfAbsent(BlockDataStorage::load, BlockDataStorage::new, ID);
        //#endif
    }

    /** Existing section data, or {@code null} if this section never held any block data. */
    public BlockDataSection sectionIfPresent(long sectionKey) {
        return sections.get(sectionKey);
    }

    public BlockDataSection sectionOrCreate(long sectionKey) {
        return sections.computeIfAbsent(sectionKey, key -> new BlockDataSection());
    }

    /** Drops a section's storage once it no longer holds any data, so empty sections cost nothing to persist. */
    public void evictIfEmpty(long sectionKey) {
        BlockDataSection data = sections.get(sectionKey);
        if (data != null && data.isEmpty()) {
            sections.remove(sectionKey);
        }
    }

    //#if MC >= 1.21.1
    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        writeInto(tag);
        return tag;
    }
    //#else
    //$$ @Override
    //$$ public CompoundTag save(CompoundTag tag) {
    //$$ writeInto(tag);
    //$$ return tag;
    //$$ }
    //#endif

    private void writeInto(CompoundTag tag) {
        CompoundTag sectionsTag = new CompoundTag();
        for (Long2ObjectOpenHashMap.Entry<BlockDataSection> entry : sections.long2ObjectEntrySet()) {
            if (!entry.getValue().isEmpty()) {
                sectionsTag.put(Long.toString(entry.getLongKey()), entry.getValue().write());
            }
        }
        tag.put(SECTIONS_TAG, sectionsTag);
    }

    private static BlockDataStorage load(CompoundTag tag) {
        BlockDataStorage storage = new BlockDataStorage();
        if (tag.contains(SECTIONS_TAG, net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag sectionsTag = tag.getCompound(SECTIONS_TAG);
            for (String key : sectionsTag.getAllKeys()) {
                long sectionKey = Long.parseLong(key);
                BlockDataSection data = BlockDataSection.read(sectionsTag.getCompound(key));
                if (!data.isEmpty()) {
                    storage.sections.put(sectionKey, data);
                }
            }
        }
        return storage;
    }
}
