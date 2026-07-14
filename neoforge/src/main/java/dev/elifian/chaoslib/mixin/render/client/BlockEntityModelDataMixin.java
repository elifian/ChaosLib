package dev.elifian.chaoslib.mixin.render.client;

import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.renderer.block.StaticGeoRenderStateResolver;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Feeds the block entity's static render state to NeoForge's chunk mesher. The state itself is
 * kept by the common {@link BlockEntityMixin}; only this hand-off is loader-specific.
 */
@SuppressWarnings("AddedMixinMembersNamePattern")
@Mixin(BlockEntity.class)
abstract class BlockEntityModelDataMixin {
    @Unique
    private static final StaticGeoRenderStateResolver CHAOS_STATIC_RENDER_STATE_RESOLVER = new StaticGeoRenderStateResolver();

    public ModelData getModelData() {
        if ((Object) this instanceof GeoBlockEntity geoBlockEntity) {
            return CHAOS_STATIC_RENDER_STATE_RESOLVER.resolve(geoBlockEntity);
        }

        return ModelData.EMPTY;
    }
}
