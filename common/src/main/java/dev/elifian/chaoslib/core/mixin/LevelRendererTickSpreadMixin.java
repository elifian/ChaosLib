package dev.elifian.chaoslib.core.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.api.tick.ChaosTickSpreading;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelRenderer.class)
abstract class LevelRendererTickSpreadMixin {
    @ModifyVariable(method = "renderEntity", at = @At("HEAD"), argsOnly = true)
    private float chaoslib$spreadPartialTick(float partialTick, Entity entity, double cameraX, double cameraY, double cameraZ, float framePartialTick, PoseStack poseStack, MultiBufferSource buffers) {
        return ChaosTickSpreading.partialTick(entity, partialTick);
    }
}
