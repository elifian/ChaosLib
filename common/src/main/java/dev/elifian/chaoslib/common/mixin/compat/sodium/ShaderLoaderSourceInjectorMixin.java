//#file-if MC < 26.3
//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.common.mixin.compat.sodium;
//$$
//$$ import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumTerrainColorInjector;
//$$ import net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader;
//$$ import net.minecraft.resources.ResourceLocation;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//$$
//$$ @Mixin(value = ShaderLoader.class, remap = false)
//$$ abstract class ShaderLoaderSourceInjectorMixin {
    //$$ @Inject(method = "getShaderSource", at = @At("RETURN"), cancellable = true, remap = false)
    //$$ private static void chaosLib$injectColoredLight(ResourceLocation location, CallbackInfoReturnable<String> cir) {
        //$$ if (!location.getNamespace().equals("sodium")) return;
//$$
        //$$ String path = location.getPath();
        //$$ if (path.equals("blocks/block_layer_opaque.vsh")) {
            //$$ cir.setReturnValue(ChaosSodiumTerrainColorInjector.injectVertex(cir.getReturnValue()));
        //$$ } else if (path.equals("blocks/block_layer_opaque.fsh")) {
            //$$ cir.setReturnValue(ChaosSodiumTerrainColorInjector.injectFragment(cir.getReturnValue()));
        //$$ }
    //$$ }
//$$ }
//#endif
