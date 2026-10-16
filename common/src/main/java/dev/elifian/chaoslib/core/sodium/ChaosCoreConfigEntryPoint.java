//#if MC >= 1.21.1
package dev.elifian.chaoslib.core.sodium;

import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPointForge;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

@ConfigEntryPointForge("chaoslib_core")
public class ChaosCoreConfigEntryPoint implements ConfigEntryPoint {
    private static final String CHAOSLIB_ENTRY_POINT =
            "dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumConfigEntryPoint";
    private static final ResourceLocation ICON = ResourceLocation.fromNamespaceAndPath("chaoslib", "icon/38.png");
    private static final int THEME_RGB = 0xE85A4A;

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        if (isChaosLibPresent()) {
            return;
        }
        builder.registerOwnModOptions()
                .setName("ChaosLib")
                .setNonTintedIcon(ICON)
                .setColorTheme(builder.createColorTheme().setBaseThemeRGB(THEME_RGB))
                .addPage(builder.createOptionPage()
                        .setName(Component.translatable("chaoslib.sodium.page.gpu"))
                        .addOptionGroup(builder.createOptionGroup()
                                .addOption(ChaosCoreSodiumOptions.graphicsApi(builder))))
                .addPage(ChaosCoreSodiumOptions.additionalPage(builder));
    }

    private static boolean isChaosLibPresent() {
        try {
            Class.forName(CHAOSLIB_ENTRY_POINT, false, ChaosCoreConfigEntryPoint.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException exception) {
            return false;
        }
    }
}
//#endif
