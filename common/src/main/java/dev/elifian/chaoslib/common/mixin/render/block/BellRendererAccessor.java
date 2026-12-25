//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.block;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.blockentity.BellRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BellRenderer.class)
public interface BellRendererAccessor {
    @Accessor("bellBody")
    ModelPart chaoslib$bellBody();
}
