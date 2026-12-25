//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.block;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.blockentity.BedRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BedRenderer.class)
public interface BedRendererAccessor {
    @Accessor("headRoot")
    ModelPart chaoslib$headRoot();

    @Accessor("footRoot")
    ModelPart chaoslib$footRoot();
}
