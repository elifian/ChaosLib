package dev.elifian.chaoslib.animatable.state;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

@OnlyIn(Dist.CLIENT)
final class GeoClientRenderInvalidationCache {
    private static final Set<Long> SCHEDULED_SECTIONS = new HashSet<>();
    private static final Map<BlockEntity, Long> MODEL_DATA_UPDATES = new WeakHashMap<>();
    private static ClientWorld lastWorld;
    private static long lastWorldTime = Long.MIN_VALUE;

    private GeoClientRenderInvalidationCache() {
    }

    static void requestModelDataUpdate(BlockEntity blockEntity) {
        if (!(blockEntity.getWorld() instanceof ClientWorld world)) {
            blockEntity.requestModelDataUpdate();
            return;
        }

        prepareWindow(world);
        Long lastUpdate = MODEL_DATA_UPDATES.get(blockEntity);
        if (lastUpdate != null && lastUpdate == lastWorldTime) {
            return;
        }

        MODEL_DATA_UPDATES.put(blockEntity, lastWorldTime);
        blockEntity.requestModelDataUpdate();
    }

    static boolean shouldScheduleSectionRender(BlockEntity blockEntity) {
        if (!(blockEntity.getWorld() instanceof ClientWorld world)) {
            return true;
        }

        prepareWindow(world);
        return SCHEDULED_SECTIONS.add(sectionKey(blockEntity.getPos()));
    }

    private static void prepareWindow(ClientWorld world) {
        long worldTime = world.getTime();
        if (world != lastWorld || worldTime != lastWorldTime) {
            lastWorld = world;
            lastWorldTime = worldTime;
            SCHEDULED_SECTIONS.clear();
            MODEL_DATA_UPDATES.clear();
        }
    }

    private static long sectionKey(BlockPos pos) {
        return ChunkSectionPos.from(
                ChunkSectionPos.getSectionCoord(pos.getX()),
                ChunkSectionPos.getSectionCoord(pos.getY()),
                ChunkSectionPos.getSectionCoord(pos.getZ())
        ).asLong();
    }
}
