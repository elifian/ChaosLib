//#file-if MC < 26.3
//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.common.mixin.compat.sodium;
//$$
//$$ import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumColorVolumeUniforms;
//$$ import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderOptions;
//$$ import net.caffeinemc.mods.sodium.client.render.chunk.shader.DefaultShaderInterface;
//$$ import net.caffeinemc.mods.sodium.client.render.chunk.shader.ShaderBindingContext;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.Unique;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//$$
//$$ @Mixin(value = DefaultShaderInterface.class, remap = false)
//$$ abstract class DefaultShaderInterfaceMixin {
    //$$ @Unique
    //$$ private ChaosSodiumColorVolumeUniforms chaosLib$colorVolume;
//$$
    //$$ @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    //$$ private void chaosLib$bindColorVolumeUniforms(ShaderBindingContext context, ChunkShaderOptions options, CallbackInfo ci) {
        //$$ this.chaosLib$colorVolume = new ChaosSodiumColorVolumeUniforms(context);
    //$$ }
//$$
    //$$ @Inject(method = "setupState", at = @At("RETURN"), remap = false)
    //$$ private void chaosLib$setupColorVolume(CallbackInfo ci) {
        //$$ this.chaosLib$colorVolume.setup();
    //$$ }
//$$ }
//#endif
