package dev.elifian.chaoslib.engine.hook;

import dev.elifian.chaoslib.api.blockdata.BlockDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import org.jetbrains.annotations.Nullable;

/**
 * Serves a detached {@link BlockDataBlockEntity} for positions whose block stores its inventory in block data,
 * so third-party code that only knows {@code getBlockEntity} still finds the container.
 *
 * <p>Only reached when the chunk itself found nothing, which is also why no cache is kept: a hit means the
 * position genuinely has no block entity, and building the view allocates nothing beyond the view.
 */
public final class LevelChunkBlockDataHooks {
    private LevelChunkBlockDataHooks() {
    }

    @Nullable
    public static BlockEntity virtualBlockEntity(LevelChunk chunk, BlockPos pos) {
        if (!(chunk.getLevel() instanceof ServerLevel level)) {
            return null;
        }
        BlockDataBlockEntity virtual = BlockDataBlockEntity.of(pos, chunk.getBlockState(pos));
        if (virtual != null) {
            virtual.setLevel(level);
        }
        return virtual;
    }
}
