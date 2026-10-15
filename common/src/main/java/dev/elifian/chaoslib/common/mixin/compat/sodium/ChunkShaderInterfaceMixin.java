//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.common.mixin.compat.sodium;
//$$
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
//$$ import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
//$$ import me.jellysquid.mods.sodium.client.gl.shader.uniform.GlUniformFloat3v;
//$$ import me.jellysquid.mods.sodium.client.gl.shader.uniform.GlUniformInt;
//$$ import me.jellysquid.mods.sodium.client.render.chunk.shader.ChunkShaderInterface;
//$$ import me.jellysquid.mods.sodium.client.render.chunk.shader.ChunkShaderOptions;
//$$ import me.jellysquid.mods.sodium.client.render.chunk.shader.ShaderBindingContext;
//$$ import net.minecraft.world.phys.Vec3;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.Unique;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//$$
//$$ @Mixin(value = ChunkShaderInterface.class, remap = false)
//$$ abstract class ChunkShaderInterfaceMixin {
   //$$ @Unique
   //$$ private GlUniformFloat3v chaosLib$cameraWorldPos;
   //$$ @Unique
   //$$ private GlUniformFloat3v chaosLib$colorVolumeOrigin;
   //$$ @Unique
   //$$ private GlUniformFloat3v chaosLib$colorVolumeSize;
   //$$ @Unique
   //$$ private GlUniformInt chaosLib$colorVolumeSampler;
//$$
   //$$ @Inject(method = "<init>", at = @At("RETURN"), remap = false)
   //$$ private void chaosLib$bindColorVolumeUniforms(ShaderBindingContext context, ChunkShaderOptions options,
           //$$ CallbackInfo ci) {
       //$$ chaosLib$cameraWorldPos = context.bindUniform("chaos_CameraWorldPos", GlUniformFloat3v::new);
       //$$ chaosLib$colorVolumeOrigin = context.bindUniform("chaos_ColorVolumeOrigin", GlUniformFloat3v::new);
       //$$ chaosLib$colorVolumeSize = context.bindUniform("chaos_ColorVolumeSize", GlUniformFloat3v::new);
       //$$ chaosLib$colorVolumeSampler = context.bindUniform("chaos_ColorVolumeSampler", GlUniformInt::new);
   //$$ }
//$$
   //$$ @Inject(method = "setupState", at = @At("RETURN"), remap = false)
   //$$ private void chaosLib$setupColorVolume(CallbackInfo ci) {
       //$$ if (chaosLib$colorVolumeOrigin == null || chaosLib$colorVolumeSize == null
               //$$ || chaosLib$colorVolumeSampler == null || chaosLib$cameraWorldPos == null) {
           //$$ return;
       //$$ }
//$$
       //$$ if (!ChaosGpuWorldLightVolumeStorage.ensureColorVolumeReady()) {
           //$$ chaosLib$colorVolumeSize.set(0.0f, 0.0f, 0.0f);
           //$$ return;
       //$$ }
//$$
       //$$ Vec3 cameraPos = ChaosGpuWorldLightVolumeStorage.getLastCameraPos();
       //$$ chaosLib$cameraWorldPos.set((float) cameraPos.x, (float) cameraPos.y, (float) cameraPos.z);
       //$$ chaosLib$colorVolumeOrigin.set(
               //$$ (float) ChaosGpuWorldLightVolumeStorage.getBlockOriginX(),
               //$$ (float) ChaosGpuWorldLightVolumeStorage.getBlockOriginY(),
               //$$ (float) ChaosGpuWorldLightVolumeStorage.getBlockOriginZ());
       //$$ chaosLib$colorVolumeSize.set(
               //$$ (float) ChaosGpuWorldLightVolumeStorage.getVolumeSizeX(),
               //$$ (float) ChaosGpuWorldLightVolumeStorage.getVolumeSizeY(),
               //$$ (float) ChaosGpuWorldLightVolumeStorage.getVolumeSizeZ());
       //$$ chaosLib$colorVolumeSampler.setInt(ChaosGpuLayout.UNIT_COLOR_LIGHT_VOLUME);
       //$$ ChaosGpuWorldLightVolumeStorage.bindColorTexture(ChaosGpuLayout.UNIT_COLOR_LIGHT_VOLUME);
   //$$ }
//$$ }
//#endif
