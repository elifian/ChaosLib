package dev.elifian.chaoslib.platform.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.api.renderer.GeoBlockRenderer;
import dev.elifian.chaoslib.platform.render.GeoFrozenRenderSupport;
import dev.elifian.chaoslib.platform.services.StaticModelHelper;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * Fabric has no equivalent of NeoForge's baked-model extensions, so static baking is off:
 * block entities always render through the live geo path.
 */
public final class FabricStaticModelHelper implements StaticModelHelper {
    @Override
    public <T extends BlockEntity & GeoBlockEntity> GeoFrozenRenderSupport<T> createFrozenRenderSupport() {
        return new NoFrozenRenderSupport<>();
    }

    @Override
    public void clearStaticRenderCaches() {
    }

    @Override
    public void requestModelDataUpdate(BlockEntity blockEntity) {
    }

    @Override
    public <T extends BlockEntity> AABB getRenderBoundingBox(BlockEntityRenderer<T> renderer, T blockEntity) {
        return new AABB(blockEntity.getBlockPos());
    }

    private static final class NoFrozenRenderSupport<T extends BlockEntity & GeoBlockEntity>
            implements GeoFrozenRenderSupport<T> {
        @Override
        public boolean shouldRenderFrozen(GeoBlockRenderer<T> renderer, T animatable) {
            return false;
        }

        @Override
        public boolean renderFrozen(GeoBlockRenderer<T> renderer, PoseStack poseStack, T animatable,
                                    MultiBufferSource bufferSource, float partialTick, int packedLight, int packedOverlay) {
            return false;
        }

        @Override
        public void onReturnToLive(T animatable) {
        }

        @Override
        public void clear(T animatable) {
        }

        @Override
        public void applyThawTransitionIfActive(GeoBlockRenderer<T> renderer, T animatable, float partialTick) {
        }

        @Override
        public boolean hasActiveThawTransition(T animatable) {
            return false;
        }
    }
}
