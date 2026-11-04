//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.engine.client;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelRenderer.class)
public interface LevelRendererTicksAccessor {
    @Accessor("ticks")
    int chaoslib$ticks();
}
