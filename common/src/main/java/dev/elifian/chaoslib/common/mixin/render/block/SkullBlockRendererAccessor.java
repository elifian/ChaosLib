//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.block;

import java.util.Map;
import net.minecraft.client.model.SkullModelBase;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.world.level.block.SkullBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SkullBlockRenderer.class)
public interface SkullBlockRendererAccessor {
    @Accessor("modelByType")
    Map<SkullBlock.Type, SkullModelBase> chaoslib$modelByType();
}
