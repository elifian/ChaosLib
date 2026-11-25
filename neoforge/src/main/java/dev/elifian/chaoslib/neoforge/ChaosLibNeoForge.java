package dev.elifian.chaoslib.neoforge;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.init.ChaosExampleRegistrations;
import dev.elifian.chaoslib.common.init.ChaosLibBootstrap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(ChaosLib.MOD_ID)
public final class ChaosLibNeoForge {
    public ChaosLibNeoForge(IEventBus modEventBus, ModContainer container) {
        NeoForgeRegistration.bind(modEventBus);
        NeoForgeNetwork.bind(modEventBus);
        if (FMLEnvironment.getDist() == Dist.CLIENT) NeoForgeClientLifecycle.bind(modEventBus, container);

        ChaosLibBootstrap.init();
        if (FMLEnvironment.getDist() == Dist.CLIENT) ChaosLibBootstrap.initClient();

        modEventBus.addListener(NeoForgeBlockDataCapabilities::register);
        modEventBus.addListener(FMLCommonSetupEvent.class, event ->
                event.enqueueWork(ChaosExampleRegistrations::publish));
    }
}
