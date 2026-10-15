package dev.elifian.chaoslib.common.mixin.render.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.elifian.chaoslib.common.renderer.hook.TridentBuiltinRendererHooks;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockEntityWithoutLevelRenderer.class)
abstract class TridentBuiltinRendererMixin {
    @ModifyExpressionValue(
            method = "renderByItem",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z", ordinal = 1)
    )
    private boolean chaosRenderExampleTrident(boolean vanillaTrident, ItemStack stack) {
        return TridentBuiltinRendererHooks.isTrident(vanillaTrident, stack);
    }
}
