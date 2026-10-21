//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.api.renderer;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;

/** Render state extracted for a {@link GeoEntityRenderer}; the animatable is drawn from the live entity. */
@ChaosApi.Since("2.2.0")
public class GeoEntityRenderState<T extends Entity & GeoAnimatable> extends EntityRenderState {
    public T entity;
    public float partialTick;
    public float entityYaw;
}
