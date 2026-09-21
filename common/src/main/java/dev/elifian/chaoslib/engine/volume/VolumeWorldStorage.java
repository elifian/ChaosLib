package dev.elifian.chaoslib.engine.volume;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Per-{@link ServerLevel} owner of every {@link VolumeSectionData}, keyed by {@code SectionPos#asLong}.
 *
 * <p>Piggybacks on vanilla's {@link SavedData}/{@code DimensionDataStorage} machinery for persistence
 * (one file per level, same mechanism used by map data, raid data, etc.) instead of a bespoke chunk-NBT hook:
 * sections are loaded/saved together as a single document, which keeps the format simple and avoids having to
 * intercept every chunk (de)serialization path on every loader.
 */
public final class VolumeWorldStorage extends SavedData {
    private static final String ID = "chaoslib_volume_data";
    private static final String SECTIONS_TAG = "sections";

    private final Long2ObjectOpenHashMap<VolumeSectionData> sections = new Long2ObjectOpenHashMap<>();

    public static VolumeWorldStorage get(ServerLevel level) {
        //#if MC >= 1.21.1
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<VolumeWorldStorage>(VolumeWorldStorage::new, (tag, registries) -> load(tag), null), ID
        );
        //#else
        //$$ return level.getDataStorage().computeIfAbsent(VolumeWorldStorage::load, VolumeWorldStorage::new, ID);
        //#endif
    }

    /** Existing section data, or {@code null} if this section never held any volume data. */
    public VolumeSectionData sectionIfPresent(long sectionKey) {
        return sections.get(sectionKey);
    }

    public VolumeSectionData sectionOrCreate(long sectionKey) {
        return sections.computeIfAbsent(sectionKey, key -> new VolumeSectionData());
    }

    /** Drops a section's storage once it no longer holds any data, so empty sections cost nothing to persist. */
    public void evictIfEmpty(long sectionKey) {
        VolumeSectionData data = sections.get(sectionKey);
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
        for (Long2ObjectOpenHashMap.Entry<VolumeSectionData> entry : sections.long2ObjectEntrySet()) {
            if (!entry.getValue().isEmpty()) {
                sectionsTag.put(Long.toString(entry.getLongKey()), entry.getValue().write());
            }
        }
        tag.put(SECTIONS_TAG, sectionsTag);
    }

    private static VolumeWorldStorage load(CompoundTag tag) {
        VolumeWorldStorage storage = new VolumeWorldStorage();
        if (tag.contains(SECTIONS_TAG, net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag sectionsTag = tag.getCompound(SECTIONS_TAG);
            for (String key : sectionsTag.getAllKeys()) {
                long sectionKey = Long.parseLong(key);
                VolumeSectionData data = VolumeSectionData.read(sectionsTag.getCompound(key));
                if (!data.isEmpty()) {
                    storage.sections.put(sectionKey, data);
                }
            }
        }
        return storage;
    }
}
