//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.block;

import java.util.Map;
import net.minecraft.client.renderer.blockentity.HangingSignRenderer;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HangingSignRenderer.class)
public interface HangingSignRendererAccessor {
    @Accessor("hangingSignModels")
    Map<WoodType, HangingSignRenderer.HangingSignModel> chaoslib$hangingSignModels();
}
