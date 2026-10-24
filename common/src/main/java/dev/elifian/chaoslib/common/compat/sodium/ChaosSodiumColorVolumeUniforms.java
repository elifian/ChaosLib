//#file-if MC < 26.3
//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.common.compat.sodium;
//$$
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
//$$ import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
//$$ import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformFloat3v;
//$$ import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformInt;
//$$ import net.caffeinemc.mods.sodium.client.render.chunk.shader.ShaderBindingContext;
//$$ import net.minecraft.world.phys.Vec3;
//$$
//$$ public final class ChaosSodiumColorVolumeUniforms {
    //$$ private final GlUniformFloat3v cameraWorldPos;
    //$$ private final GlUniformFloat3v colorVolumeOrigin;
    //$$ private final GlUniformFloat3v colorVolumeSize;
    //$$ private final GlUniformInt colorVolumeSampler;
//$$
    //$$ public ChaosSodiumColorVolumeUniforms(ShaderBindingContext context) {
        //$$ this.cameraWorldPos = context.bindUniformOptional("chaos_CameraWorldPos", GlUniformFloat3v::new);
        //$$ this.colorVolumeOrigin = context.bindUniformOptional("chaos_ColorVolumeOrigin", GlUniformFloat3v::new);
        //$$ this.colorVolumeSize = context.bindUniformOptional("chaos_ColorVolumeSize", GlUniformFloat3v::new);
        //$$ this.colorVolumeSampler = context.bindUniformOptional("chaos_ColorVolumeSampler", GlUniformInt::new);
    //$$ }
//$$
    //$$ public void setup() {
        //$$ if (this.cameraWorldPos == null || this.colorVolumeOrigin == null || this.colorVolumeSize == null || this.colorVolumeSampler == null) {
            //$$ return;
        //$$ }
//$$
        //$$ if (!ChaosGpuWorldLightVolumeStorage.ensureColorVolumeReady()) {
            //$$ this.colorVolumeSize.set(0.0f, 0.0f, 0.0f);
            //$$ return;
        //$$ }
//$$
        //$$ Vec3 cameraPos = ChaosGpuWorldLightVolumeStorage.getLastCameraPos();
        //$$ this.cameraWorldPos.set((float) cameraPos.x, (float) cameraPos.y, (float) cameraPos.z);
        //$$ this.colorVolumeOrigin.set((float) ChaosGpuWorldLightVolumeStorage.getBlockOriginX(), (float) ChaosGpuWorldLightVolumeStorage.getBlockOriginY(), (float) ChaosGpuWorldLightVolumeStorage.getBlockOriginZ());
        //$$ this.colorVolumeSize.set((float) ChaosGpuWorldLightVolumeStorage.getVolumeSizeX(), (float) ChaosGpuWorldLightVolumeStorage.getVolumeSizeY(), (float) ChaosGpuWorldLightVolumeStorage.getVolumeSizeZ());
        //$$ this.colorVolumeSampler.setInt(ChaosGpuLayout.UNIT_COLOR_LIGHT_VOLUME);
        //$$ ChaosGpuWorldLightVolumeStorage.bindColorTexture(ChaosGpuLayout.UNIT_COLOR_LIGHT_VOLUME);
    //$$ }
//$$ }
//#endif
