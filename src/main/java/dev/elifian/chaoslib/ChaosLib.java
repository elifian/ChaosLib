package dev.elifian.chaoslib;

import dev.elifian.chaoslib.init.ModClientRegistries;
import dev.elifian.chaoslib.init.ModExampleRegistries;
import dev.elifian.chaoslib.init.ModNetworkRegistries;
import dev.elifian.chaoslib.util.IdentifierUtil;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ChaosLib.MOD_ID)
public final class ChaosLib {
    public static final String MOD_ID = "chaoslib";
    public static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib");

    public ChaosLib(IEventBus modEventBus) {
        ModNetworkRegistries.register(modEventBus);
        ModExampleRegistries.register(modEventBus);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ModClientRegistries.register(modEventBus);
        }
    }

    public static ResourceLocation id(String path) {
        return IdentifierUtil.id(MOD_ID, path);
    }
}
