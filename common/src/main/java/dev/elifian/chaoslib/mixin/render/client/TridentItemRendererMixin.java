package dev.elifian.chaoslib.mixin.render.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.elifian.chaoslib.api.example.item.TridentItemExample;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Applies vanilla's 2D/3D trident model selection to the bundled trident example. */
@Mixin(ItemRenderer.class)
abstract class TridentItemRendererMixin {
    @ModifyExpressionValue(
            method = "getModel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z",
                    ordinal = 0
            )
    )
    private boolean chaosUseTridentInHandModel(boolean vanillaTrident, ItemStack stack) {
        return vanillaTrident || stack.getItem() instanceof TridentItemExample;
    }

    @ModifyExpressionValue(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z",
                    ordinal = 0
            )
    )
    private boolean chaosUseTridentInventoryModel(boolean vanillaTrident, ItemStack stack) {
        return vanillaTrident || stack.getItem() instanceof TridentItemExample;
    }

    @ModifyExpressionValue(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z",
                    ordinal = 2
            )
    )
    private boolean chaosUseTridentBuiltinRenderer(boolean vanillaTrident, ItemStack stack) {
        return vanillaTrident || stack.getItem() instanceof TridentItemExample;
    }
}
