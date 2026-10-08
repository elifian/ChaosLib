package dev.elifian.chaoslib.common.mixin.engine.server;

import dev.elifian.chaoslib.common.engine.blockdata.BlockDataChunk;
import dev.elifian.chaoslib.common.engine.blockdata.BlockDataChunkHolder;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChunkAccess.class)
abstract class ChunkAccessBlockDataMixin implements BlockDataChunkHolder {
    @Unique
    private @Nullable BlockDataChunk chaoslib$blockData;

    @Override
    public @Nullable BlockDataChunk chaoslib$blockData() {
        return this.chaoslib$blockData;
    }

    @Override
    public void chaoslib$setBlockData(@Nullable BlockDataChunk data) {
        this.chaoslib$blockData = data;
    }
}
