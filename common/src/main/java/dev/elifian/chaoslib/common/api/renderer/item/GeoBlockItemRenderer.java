//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.api.renderer.item;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.renderer.hook.BlockEntityRenderDispatcherHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Draws a Geo block entity as an item with CPU immediate geometry, replacing the dispatcher's removed renderItem. */
@ClientOnly
@ChaosApi.Since("2.2.0")
public final class GeoBlockItemRenderer {
    private GeoBlockItemRenderer() {
    }

    /** Returns false when the block entity has no Geo renderer that accepts it, so the caller can draw it another way. */
    public static boolean submit(BlockEntity blockEntity, PoseStack poseStack, SubmitNodeCollector collector, int packedLight, int packedOverlay) {
        return BlockEntityRenderDispatcherHooks.submitItem(Minecraft.getInstance().getBlockEntityRenderDispatcher(), blockEntity, poseStack, collector, packedLight, packedOverlay);
    }
}
