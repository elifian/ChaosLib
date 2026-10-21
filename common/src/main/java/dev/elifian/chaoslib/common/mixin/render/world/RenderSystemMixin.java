//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.mixin.render.world;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.elifian.chaoslib.common.renderer.hook.TerrainColorLightHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderSystem.class)
abstract class RenderSystemMixin {
    @Inject(method = "bindDefaultUniforms", at = @At("TAIL"))
    private static void bindTerrainColorLight(RenderPass renderPass, CallbackInfo info) {
        TerrainColorLightHooks.bind(renderPass);
    }
}
