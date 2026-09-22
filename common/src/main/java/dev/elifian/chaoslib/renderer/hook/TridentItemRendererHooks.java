package dev.elifian.chaoslib.renderer.hook;

import dev.elifian.chaoslib.api.example.item.TridentItemExample;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.world.item.ItemStack;

/** Applies vanilla's 2D/3D trident model selection to the bundled trident example. */
@ClientOnly
public final class TridentItemRendererHooks {
    private TridentItemRendererHooks() {
    }

    public static boolean isTrident(boolean vanillaTrident, ItemStack stack) {
        return vanillaTrident || stack.getItem() instanceof TridentItemExample;
    }
}
