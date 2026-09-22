package dev.elifian.chaoslib.renderer.hook;

import dev.elifian.chaoslib.gpu.backend.ChaosGpuWorldLightUpdateDispatcher;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;

/** Entry points used by the light engine mixin, so every injection stays a single call. */
@ClientOnly
public final class LightingProviderHooks {
    private static final int LIGHT_MASK_BLOCK = 1;
    private static final int LIGHT_MASK_SKY = 1 << 1;

    private LightingProviderHooks() {
    }

    public static void onCheckBlock(BlockPos pos) {
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null) {
            return;
        }

        int sectionX = SectionPos.blockToSectionCoord(pos.getX());
        int sectionY = SectionPos.blockToSectionCoord(pos.getY());
        int sectionZ = SectionPos.blockToSectionCoord(pos.getZ());
        for (int deltaY = -1; deltaY <= 1; deltaY++) {
            for (int deltaZ = -1; deltaZ <= 1; deltaZ++) {
                for (int deltaX = -1; deltaX <= 1; deltaX++) {
                    ChaosGpuWorldLightUpdateDispatcher.postSectionDirty(
                            world,
                            SectionPos.of(sectionX + deltaX, sectionY + deltaY, sectionZ + deltaZ).asLong(),
                            LIGHT_MASK_BLOCK | LIGHT_MASK_SKY
                    );
                }
            }
        }
    }

    public static void onSetSectionStatus(SectionPos sectionPos) {
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null) {
            return;
        }

        ChaosGpuWorldLightUpdateDispatcher.postSectionDirty(world, sectionPos.asLong(), LIGHT_MASK_BLOCK | LIGHT_MASK_SKY);
    }

    public static void onEnqueueSectionData(LightLayer lightType, SectionPos sectionPos) {
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null) {
            return;
        }

        int lightMask = lightType == LightLayer.BLOCK ? LIGHT_MASK_BLOCK : LIGHT_MASK_SKY;
        ChaosGpuWorldLightUpdateDispatcher.postSectionDirty(world, sectionPos.asLong(), lightMask);
    }

    public static void markColumnDirty(ChunkPos pos) {
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null) {
            return;
        }

        ChaosGpuWorldLightUpdateDispatcher.postColumnDirty(world, pos.toLong(), LIGHT_MASK_BLOCK | LIGHT_MASK_SKY);
    }
}
