package dev.elifian.chaoslib.neoforge;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.init.ModClientRegistries;
import dev.elifian.chaoslib.init.ModExampleRegistries;
import dev.elifian.chaoslib.init.ModNetworkRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(ChaosLib.MOD_ID)
public final class ChaosLibNeoForge {
    public ChaosLibNeoForge(IEventBus modEventBus) {
        ModNetworkRegistries.register(modEventBus);
        ModExampleRegistries.register(modEventBus);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ModClientRegistries.register(modEventBus);
        }
    }
}
