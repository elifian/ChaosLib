package dev.elifian.chaoslib.mixin.fabric.render.client;

import dev.elifian.chaoslib.animatable.state.GeoRenderStateAccess;
import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.model.baked.GeoStaticModelData;
import dev.elifian.chaoslib.renderer.block.StaticGeoRenderStateResolver;
import net.fabricmc.fabric.api.rendering.data.v1.RenderAttachmentBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Fabric's counterpart to NeoForge's BlockEntity.getModelData(): hands the block entity's static
 * render state to the chunk mesher, where FabricStaticGeoBakedModel reads it back.
 */
@SuppressWarnings("AddedMixinMembersNamePattern")
@Mixin(BlockEntity.class)
abstract class BlockEntityRenderAttachmentMixin implements RenderAttachmentBlockEntity {
    @Unique
    private static final StaticGeoRenderStateResolver CHAOS_STATIC_RENDER_STATE_RESOLVER = new StaticGeoRenderStateResolver();

    @Override
    @Nullable
    public Object getRenderAttachmentData() {
        if (!((Object) this instanceof GeoBlockEntity geoBlockEntity)) {
            return null;
        }

        GeoStaticModelData.State state = CHAOS_STATIC_RENDER_STATE_RESOLVER.resolveState(geoBlockEntity);
        return state;
    }
}
