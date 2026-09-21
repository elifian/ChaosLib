package dev.elifian.chaoslib.api.volume;

import dev.elifian.chaoslib.engine.volume.VolumeSectionData;
import dev.elifian.chaoslib.engine.volume.VolumeWorldStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Handle to every {@link DataKey} field stored at one block position, without requiring that position to have
 * its own {@code BlockEntity} instance, chunk-load-time allocation, or per-object Java overhead.
 *
 * <p>Backing storage is server-authoritative only: a chunk section that has no volume data allocates nothing,
 * and reading an unset key never touches disk or allocates. Getting a handle is O(1) and allocates nothing by
 * itself; call {@link #set} to actually create storage for a position.
 *
 * <p>Visual/client synchronization is out of scope here - callers that need clients to see a value should
 * mirror it into the block's own {@code BlockState} properties (or a custom sync packet), the same way vanilla
 * synchronizes block state today. {@code VolumeData} only covers server-side authoritative storage.
 */
public final class VolumeData {
    private final ServerLevel level;
    private final long sectionKey;
    private final int localIndex;

    private VolumeData(ServerLevel level, long sectionKey, int localIndex) {
        this.level = level;
        this.sectionKey = sectionKey;
        this.localIndex = localIndex;
    }

    public static VolumeData get(ServerLevel level, BlockPos pos) {
        return new VolumeData(
                level,
                SectionPos.asLong(pos.getX(), pos.getY(), pos.getZ()),
                VolumeSectionData.localIndex(pos.getX(), pos.getY(), pos.getZ())
        );
    }

    public <T> T get(DataKey<T> key) {
        VolumeSectionData section = VolumeWorldStorage.get(level).sectionIfPresent(sectionKey);
        return section == null ? key.defaultValue() : section.get(key, localIndex);
    }

    public <T> void set(DataKey<T> key, T value) {
        VolumeWorldStorage storage = VolumeWorldStorage.get(level);
        storage.sectionOrCreate(sectionKey).set(key, localIndex, value);
        storage.setDirty();
    }

    /** True if this position holds a value for {@code key} that differs from {@link DataKey#defaultValue()}. */
    public <T> boolean contains(DataKey<T> key) {
        VolumeSectionData section = VolumeWorldStorage.get(level).sectionIfPresent(sectionKey);
        return section != null && section.contains(key, localIndex);
    }

    /** Resets one key at this position back to its default, freeing its storage if it was sparse. */
    public <T> void remove(DataKey<T> key) {
        VolumeWorldStorage storage = VolumeWorldStorage.get(level);
        VolumeSectionData section = storage.sectionIfPresent(sectionKey);
        if (section != null) {
            section.remove(key, localIndex);
            storage.setDirty();
            storage.evictIfEmpty(sectionKey);
        }
    }

    /**
     * Wipes every {@link DataKey} at {@code pos}. Called by the engine when the block occupying a position
     * changes identity (placed, broken, or replaced by a different block); not meant to be called by mod code
     * directly - blocks that want to keep their own data across a state change simply don't trigger it (see
     * {@link VolumeSectionData#clear}).
     */
    public static void onBlockIdentityChanged(ServerLevel level, BlockPos pos) {
        long sectionKey = SectionPos.asLong(pos.getX(), pos.getY(), pos.getZ());
        VolumeWorldStorage storage = VolumeWorldStorage.get(level);
        VolumeSectionData section = storage.sectionIfPresent(sectionKey);
        if (section == null) {
            return;
        }
        int localIndex = VolumeSectionData.localIndex(pos.getX(), pos.getY(), pos.getZ());
        if (section.clear(localIndex)) {
            storage.setDirty();
            storage.evictIfEmpty(sectionKey);
        }
    }
}
