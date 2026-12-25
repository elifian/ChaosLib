//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.block;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityCracks;
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityVisuals;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.SignRenderer;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The engine draws sign and hanging sign bodies; the vanilla renderer keeps drawing their text, and the body too until
 * the engine holds an instance and in the pass that cracks the engine's block entities.
 */
@Mixin(SignRenderer.class)
abstract class SignRendererMixin {
    @WrapWithCondition(method = "renderSignWithText", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/blockentity/SignRenderer;renderSign(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/world/level/block/state/properties/WoodType;Lnet/minecraft/client/model/Model;)V"))
    private boolean chaoslib$drawsBody(SignRenderer renderer, PoseStack pose, MultiBufferSource buffers, int light, int overlay, WoodType wood, Model model, @Local(argsOnly = true) SignBlockEntity sign) {
        return ChaosBlockEntityVisuals.liveResidual(sign) == null || ChaosBlockEntityCracks.drawing();
    }
}
