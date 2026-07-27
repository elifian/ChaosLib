package dev.elifian.chaoslib.platform.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.api.renderer.GeoBlockRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Renders a block entity from its frozen static bake instead of the live geo path. */
public interface GeoFrozenRenderSupport<T extends BlockEntity & GeoBlockEntity> {
    boolean shouldRenderFrozen(GeoBlockRenderer<T> renderer, T animatable);

    boolean renderFrozen(GeoBlockRenderer<T> renderer, PoseStack poseStack, T animatable,
                         MultiBufferSource bufferSource, float partialTick, int packedLight, int packedOverlay);

    void onReturnToLive(T animatable);

    void clear(T animatable);

    void applyThawTransitionIfActive(GeoBlockRenderer<T> renderer, T animatable, float partialTick);

    boolean hasActiveThawTransition(T animatable);
}
