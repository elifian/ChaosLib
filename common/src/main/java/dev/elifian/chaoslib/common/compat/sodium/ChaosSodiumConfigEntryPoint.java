//#file-if MC >= 1.21.1
package dev.elifian.chaoslib.common.compat.sodium;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.config.ChaosLibClientOptions;
import dev.elifian.chaoslib.common.config.ChaosLibSettings;
import dev.elifian.chaoslib.core.config.ChaosSetting;
import dev.elifian.chaoslib.core.sodium.ChaosCoreSodiumOptions;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPointForge;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.ModOptionsBuilder;
import net.minecraft.resources.Identifier;

@ConfigEntryPointForge(ChaosLib.MOD_ID)
public class ChaosSodiumConfigEntryPoint implements ConfigEntryPoint {
    public static final Identifier ICON = ChaosLib.id("icon/38.png");
    public static final Identifier HEADER_ICON = ChaosLib.id("icon/20.png");
    private static final int THEME_RGB = 0xE85A4A;

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        ChaosLibClientConfig.load();

        ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        ChaosLibClientOptions data = storage.getData();
        ModOptionsBuilder options = builder.registerOwnModOptions()
                .setName("ChaosLib")
                .setNonTintedIcon(ICON)
                .setColorTheme(builder.createColorTheme().setBaseThemeRGB(THEME_RGB))
                .addPage(ChaosCoreSodiumOptions.page(builder, ChaosLibSettings.generalPage(), data, storage::save))
                .addPage(ChaosCoreSodiumOptions.shaderPage(builder))
                .addPage(ChaosCoreSodiumOptions.additionalPage(builder));

        ChaosSetting.Page<ChaosLibClientOptions> individualPage = ChaosLibSettings.individualPage();
        if (!individualPage.groups().isEmpty()) options.addPage(ChaosCoreSodiumOptions.page(builder, individualPage, data, storage::save));
    }
}
