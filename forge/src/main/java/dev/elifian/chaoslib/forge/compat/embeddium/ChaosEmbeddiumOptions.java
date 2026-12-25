package dev.elifian.chaoslib.forge.compat.embeddium;

import com.google.common.collect.ImmutableList;
import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumLegacyOptions;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumOptionsStorage;
import dev.elifian.chaoslib.common.config.ChaosLibClientOptions;
import dev.elifian.chaoslib.common.config.ChaosLibSettings;
import dev.elifian.chaoslib.core.config.ChaosSetting;
import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
import net.minecraft.resources.ResourceLocation;
import org.embeddedt.embeddium.api.OptionGUIConstructionEvent;
import org.embeddedt.embeddium.client.gui.options.OptionIdentifier;

public final class ChaosEmbeddiumOptions {
    private ChaosEmbeddiumOptions() {
    }

    public static void register() {
        OptionGUIConstructionEvent.BUS.addListener(ChaosEmbeddiumOptions::addPages);
    }

    private static void addPages(OptionGUIConstructionEvent event) {
        ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        event.addPage(page(ChaosLibSettings.generalPage(), storage));
        ChaosSetting.Page<ChaosLibClientOptions> individual = ChaosLibSettings.individualPage();
        if (!individual.groups().isEmpty()) event.addPage(page(individual, storage));
    }

    private static OptionPage page(ChaosSetting.Page<ChaosLibClientOptions> page, ChaosSodiumOptionsStorage storage) {
        ImmutableList.Builder<OptionGroup> groups = ImmutableList.builder();
        for (ChaosSetting.Group<ChaosLibClientOptions> group : page.groups()) {
            OptionGroup.Builder groupBuilder = OptionGroup.createBuilder().setId(id(group.path()));
            for (ChaosSetting<ChaosLibClientOptions> setting : group.settings()) {
                groupBuilder.add(ChaosSodiumLegacyOptions.option(setting, storage, builder -> builder.setId(id(setting.path()))));
            }
            groups.add(groupBuilder.build());
        }
        return new OptionPage(OptionIdentifier.create(ChaosLib.MOD_ID, page.id()), page.title(), groups.build());
    }

    /** Embeddium ids keep their own prefix in place of the Sodium 0.8 section of the path. */
    private static ResourceLocation id(String path) {
        return ChaosLib.id("embeddium/" + path.substring(path.indexOf('/') + 1));
    }
}
