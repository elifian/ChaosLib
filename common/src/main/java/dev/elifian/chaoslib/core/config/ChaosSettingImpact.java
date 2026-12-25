package dev.elifian.chaoslib.core.config;

import dev.elifian.chaoslib.core.screen.ChaosSettingsOption;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** How much a setting costs; every Sodium API has the same three levels. */
public enum ChaosSettingImpact implements ChaosSettingsOption.Impact {
    LOW(0xFFE04A),
    MEDIUM(0xFF9A3A),
    HIGH(0xFF3B30);

    private final int color;

    ChaosSettingImpact(int color) {
        this.color = color;
    }

    @Override
    public Component label() {
        Component level = Component.translatable("chaoslib.settings.impact." + this.name().toLowerCase(Locale.ROOT)).withStyle(style -> style.withColor(this.color).withBold(this != LOW));
        return Component.translatable("chaoslib.settings.impact", level);
    }
}
