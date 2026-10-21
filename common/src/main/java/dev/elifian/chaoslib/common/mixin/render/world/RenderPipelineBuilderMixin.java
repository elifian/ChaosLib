//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.mixin.render.world;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import dev.elifian.chaoslib.common.renderer.hook.TerrainColorLightHooks;
import java.util.Map;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderPipeline.Builder.class)
abstract class RenderPipelineBuilderMixin {
    @Shadow
    @Final
    private Map<ShaderType, Identifier> shaders;

    @Inject(method = "build", at = @At("HEAD"))
    private void addTerrainColorLight(CallbackInfoReturnable<RenderPipeline> info) {
        TerrainColorLightHooks.extendPipeline((RenderPipeline.Builder) (Object) this, this.shaders.get(ShaderType.VERTEX));
    }
}
