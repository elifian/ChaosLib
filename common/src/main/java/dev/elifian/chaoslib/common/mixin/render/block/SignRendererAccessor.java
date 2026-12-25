//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.block;

import java.util.Map;
import net.minecraft.client.renderer.blockentity.SignRenderer;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SignRenderer.class)
public interface SignRendererAccessor {
    @Accessor("signModels")
    Map<WoodType, SignRenderer.SignModel> chaoslib$signModels();
}
