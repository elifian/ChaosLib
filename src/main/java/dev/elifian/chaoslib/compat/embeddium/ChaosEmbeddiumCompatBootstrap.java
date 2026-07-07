package dev.elifian.chaoslib.compat.embeddium;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.eventbus.api.IEventBus;

@OnlyIn(Dist.CLIENT)
public final class ChaosEmbeddiumCompatBootstrap {
    private ChaosEmbeddiumCompatBootstrap() {
    }

    public static void registerIfAvailable(IEventBus modEventBus) {
        if (!ModList.get().isLoaded("embeddium")) {
            return;
        }

        ChaosEmbeddiumCompat.register(modEventBus);
    }
}
