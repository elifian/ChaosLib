//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.block;

import net.minecraft.client.model.ShulkerModel;
import net.minecraft.client.renderer.blockentity.ShulkerBoxRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ShulkerBoxRenderer.class)
public interface ShulkerBoxRendererAccessor {
    @Accessor("model")
    ShulkerModel<?> chaoslib$model();
}
