package dev.elifian.chaoslib.common.engine.hook;

import dev.elifian.chaoslib.common.api.blockdata.BlockDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import org.jetbrains.annotations.Nullable;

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
