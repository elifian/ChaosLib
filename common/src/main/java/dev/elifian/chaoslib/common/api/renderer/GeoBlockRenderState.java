//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.api.renderer;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.animatable.GeoBlockEntity;
import net.minecraft.CrashReportCategory;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Render state extracted for a {@link GeoBlockRenderer}; the animatable is drawn from the live block entity. */
@ChaosApi.Since("2.2.0")
public class GeoBlockRenderState<T extends BlockEntity & GeoBlockEntity> extends BlockEntityRenderState {
    public T blockEntity;
    public float partialTick;

    @Override
    public void fillCrashReportCategory(CrashReportCategory category) {
        super.fillCrashReportCategory(category);
        if (this.blockEntity != null) this.blockEntity.fillCrashReportCategory(category);
    }
}
