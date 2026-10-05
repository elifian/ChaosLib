package dev.elifian.chaoslib.forge;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.init.ChaosExampleRegistrations;
import dev.elifian.chaoslib.common.init.ChaosLibBootstrap;
import dev.elifian.chaoslib.forge.compat.embeddium.ChaosEmbeddiumDebugOverlay;
import dev.elifian.chaoslib.forge.compat.embeddium.ChaosEmbeddiumOptions;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(ChaosLib.MOD_ID)
public final class ChaosLibForge {
    public ChaosLibForge() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ForgeRegistrationHelper.bind(modEventBus);
        ForgeNetworkHelper.bind(modEventBus);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ForgeClientLifecycleHelper.bind(modEventBus);
        }

        ChaosLibBootstrap.init();
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ChaosLibBootstrap.initClient();
            ChaosEmbeddiumDebugOverlay.install();
            if (ModList.get().isLoaded("embeddium")) {
                ChaosEmbeddiumOptions.register();
            }
        }

        modEventBus.addListener((FMLCommonSetupEvent event) ->
                event.enqueueWork(ChaosExampleRegistrations::publish));
    }
}
