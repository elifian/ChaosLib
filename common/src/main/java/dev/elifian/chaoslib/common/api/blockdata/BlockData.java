package dev.elifian.chaoslib.common.api.blockdata;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.engine.blockdata.BlockDataChunk;
import dev.elifian.chaoslib.common.engine.blockdata.BlockDataChunkHolder;
import dev.elifian.chaoslib.common.engine.blockdata.BlockDataSection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/**
 * {@link DataKey} values stored at one block position without a block entity. Values are server-side only and saved
 * in the chunk NBT; sections without data allocate nothing, and reading an unset key allocates nothing. Clients
 * do not see these values: mirror what they need into block state properties or a packet.
 */
@ChaosApi.Since("2.2.0")
public final class BlockData {
    private final ServerLevel level;
    private final BlockPos pos;
    private final int sectionY;
    private final int localIndex;

    private BlockData(ServerLevel level, BlockPos pos) {
        this.level = level;
        this.pos = pos.immutable();
        this.sectionY = SectionPos.blockToSectionCoord(pos.getY());
        this.localIndex = BlockDataSection.localIndex(pos.getX(), pos.getY(), pos.getZ());
    }

    public static BlockData get(ServerLevel level, BlockPos pos) {
        return new BlockData(level, pos);
    }

    public <T> T get(DataKey<T> key) {
        BlockDataSection section = sectionIfPresent(chunk());
        return section == null ? key.defaultValue() : section.get(key, localIndex);
    }

    public <T> void set(DataKey<T> key, T value) {
        LevelChunk chunk = chunk();
        ((BlockDataChunkHolder) chunk).chaoslib$blockDataOrCreate().sectionOrCreate(sectionY).set(key, localIndex, value);
//#if MC >= 26.3
        //$$ chunk.markUnsaved();
//#else
        chunk.setUnsaved(true);
//#endif
    }

    /** Whether the position holds a value other than {@link DataKey#defaultValue()}. */
    public <T> boolean contains(DataKey<T> key) {
        BlockDataSection section = sectionIfPresent(chunk());
        return section != null && section.contains(key, localIndex);
    }

    /** Resets the key to its default and frees sparse storage. */
    public <T> void remove(DataKey<T> key) {
        LevelChunk chunk = chunk();
        BlockDataSection section = sectionIfPresent(chunk);
        if (section != null) {
            section.remove(key, localIndex);
            changed(chunk);
        }
    }

    /**
     * Engine hook, not for mod code: wipes the position's data when a different block is placed, broken or replaced
     * there. Changing the state of the same block keeps the data.
     */
    public static void onBlockIdentityChanged(ServerLevel level, BlockPos pos) {
        BlockData data = new BlockData(level, pos);
        LevelChunk chunk = data.chunk();
        BlockDataSection section = data.sectionIfPresent(chunk);
        if (section != null && section.clear(data.localIndex)) data.changed(chunk);
    }

    private LevelChunk chunk() {
        return level.getChunkAt(pos);
    }

    @Nullable
    private BlockDataSection sectionIfPresent(LevelChunk chunk) {
        BlockDataChunk data = ((BlockDataChunkHolder) chunk).chaoslib$blockData();
        return data == null ? null : data.sectionIfPresent(sectionY);
    }

    private void changed(LevelChunk chunk) {
        BlockDataChunk data = ((BlockDataChunkHolder) chunk).chaoslib$blockData();
        data.evictIfEmpty(sectionY);
//#if MC >= 26.3
        //$$ chunk.markUnsaved();
//#else
        chunk.setUnsaved(true);
//#endif
    }
}
