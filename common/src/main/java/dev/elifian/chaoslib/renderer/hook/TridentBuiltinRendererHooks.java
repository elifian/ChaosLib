package dev.elifian.chaoslib.renderer.hook;

import dev.elifian.chaoslib.api.example.item.TridentItemExample;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.world.item.ItemStack;

/** Lets vanilla's built-in trident renderer draw the bundled trident example. */
@ClientOnly
public final class TridentBuiltinRendererHooks {
    private TridentBuiltinRendererHooks() {
    }

    public static boolean isTrident(boolean vanillaTrident, ItemStack stack) {
        return vanillaTrident || stack.getItem() instanceof TridentItemExample;
    }
}
