package dev.elifian.chaoslib.core.mixin;


import dev.elifian.chaoslib.common.api.tick.ChaosTickSpreading;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
//#if MC < 26.3
import com.mojang.blaze3d.vertex.PoseStack;
//#endif
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.extract.LevelExtractor;
//#else
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
//#endif

//#if MC >= 26.3
//$$ @Mixin(LevelExtractor.class)
//#else
@Mixin(LevelRenderer.class)
//#endif
abstract class LevelRendererTickSpreadMixin {
//#if MC >= 26.3
    //$$ @ModifyVariable(method = "extractEntity", at = @At("HEAD"), argsOnly = true)
    //$$ private float chaoslib$spreadPartialTick(float partialTick, Entity entity) {
        //$$ return ChaosTickSpreading.partialTick(entity, partialTick);
    //$$ }
//#else
    @ModifyVariable(method = "renderEntity", at = @At("HEAD"), argsOnly = true)
    private float chaoslib$spreadPartialTick(float partialTick, Entity entity, double cameraX, double cameraY, double cameraZ, float framePartialTick, PoseStack poseStack, MultiBufferSource buffers) {
        return ChaosTickSpreading.partialTick(entity, partialTick);
    }
//#endif
}
