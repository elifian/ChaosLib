//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.block;

import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BlockModel.class)
public interface JsonUnbakedModelAccessor {
    @Accessor("parentLocation")
    ResourceLocation getParentId();
}
