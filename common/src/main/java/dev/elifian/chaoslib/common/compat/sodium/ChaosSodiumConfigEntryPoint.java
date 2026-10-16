//#if MC >= 1.21.1
package dev.elifian.chaoslib.common.compat.sodium;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.core.sodium.ChaosCoreSodiumOptions;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPointForge;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.ModOptionsBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionPageBuilder;
import net.minecraft.resources.ResourceLocation;

@ConfigEntryPointForge(ChaosLib.MOD_ID)
public class ChaosSodiumConfigEntryPoint implements ConfigEntryPoint {
    public static final ResourceLocation ICON = ChaosLib.id("icon/38.png");
    public static final ResourceLocation HEADER_ICON = ChaosLib.id("icon/20.png");
    private static final int THEME_RGB = 0xE85A4A;

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        ChaosLibClientConfig.load();

        ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        ModOptionsBuilder options = builder.registerOwnModOptions()
                .setName("ChaosLib")
                .setNonTintedIcon(ICON)
                .setColorTheme(builder.createColorTheme().setBaseThemeRGB(THEME_RGB))
                .addPage(ChaosSodiumOptionGroupFactory.createGlobalPage(builder, storage))
                .addPage(ChaosCoreSodiumOptions.additionalPage(builder));

        OptionPageBuilder individualPage = ChaosSodiumOptionGroupFactory.createIndividualPage(builder, storage);
        if (individualPage != null) {
            options.addPage(individualPage);
        }
    }
}
//#endif
