package dev.elifian.chaoslib.common.mixin.render.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.elifian.chaoslib.common.renderer.hook.TridentItemRendererHooks;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemRenderer.class)
abstract class TridentItemRendererMixin {
    @ModifyExpressionValue(
            method = "getModel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z", ordinal = 0)
    )
    private boolean chaosUseTridentInHandModel(boolean vanillaTrident, ItemStack stack) {
        return TridentItemRendererHooks.isTrident(vanillaTrident, stack);
    }

    @ModifyExpressionValue(
            method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z", ordinal = 0)
    )
    private boolean chaosUseTridentInventoryModel(boolean vanillaTrident, ItemStack stack) {
        return TridentItemRendererHooks.isTrident(vanillaTrident, stack);
    }

    @ModifyExpressionValue(
            method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z", ordinal = 2)
    )
    private boolean chaosUseTridentBuiltinRenderer(boolean vanillaTrident, ItemStack stack) {
        return TridentItemRendererHooks.isTrident(vanillaTrident, stack);
    }
}
