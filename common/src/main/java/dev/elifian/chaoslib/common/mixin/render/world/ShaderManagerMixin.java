//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.mixin.render.world;

import com.google.common.collect.ImmutableMap;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import dev.elifian.chaoslib.common.renderer.hook.TerrainColorLightHooks;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ShaderManager.class)
abstract class ShaderManagerMixin {
    @ModifyVariable(method = "loadShader", at = @At("STORE"), ordinal = 0)
    private static String injectTerrainColorLight(String contents, Identifier location, Resource resource, ShaderType type, ImmutableMap.Builder<?, String> output) {
        return TerrainColorLightHooks.injectShader(location, contents);
    }
}
