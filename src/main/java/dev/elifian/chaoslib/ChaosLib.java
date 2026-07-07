package dev.elifian.chaoslib;

import dev.elifian.chaoslib.init.ModClientRegistries;
import dev.elifian.chaoslib.init.ModNetworkRegistries;
import dev.elifian.chaoslib.util.IdentifierUtil;
import net.minecraft.util.Identifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ChaosLib.MOD_ID)
public final class ChaosLib {
    public static final String MOD_ID = "chaoslib";
    public static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib");

    public ChaosLib() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModNetworkRegistries.register();
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ModClientRegistries.register(modEventBus);
        }
    }

    public static Identifier id(String path) {
        return IdentifierUtil.id(MOD_ID, path);
    }
}
