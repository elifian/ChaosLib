//#file-if MC < 26.3
package dev.elifian.chaoslib.common.renderer.hook;

import dev.elifian.chaoslib.common.api.example.item.TridentItemExample;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.world.item.ItemStack;

@ClientOnly
public final class TridentBuiltinRendererHooks {
    private TridentBuiltinRendererHooks() {
    }

    public static boolean isTrident(boolean vanillaTrident, ItemStack stack) {
        return vanillaTrident || stack.getItem() instanceof TridentItemExample;
    }
}
