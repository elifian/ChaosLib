//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.block;

import net.minecraft.client.model.SkullModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SkullModel.class)
public interface SkullModelAccessor {
    @Accessor("root")
    ModelPart chaoslib$root();
}
