//#file-if MC < 1.21.1
package dev.elifian.chaoslib.fabric.compat.sodium;

import com.google.common.collect.ImmutableList;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumLegacyOptions;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumOptionsStorage;
import dev.elifian.chaoslib.common.config.ChaosLibClientOptions;
import dev.elifian.chaoslib.common.config.ChaosLibSettings;
import dev.elifian.chaoslib.core.config.ChaosSetting;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
import me.jellysquid.mods.sodium.client.gui.options.OptionPage;

public final class FabricSodiumOptions {
    private FabricSodiumOptions() {
    }

    public static List<OptionPage> createPages() {
        ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        List<OptionPage> pages = new ArrayList<>();
        pages.add(page(ChaosLibSettings.generalPage(), storage));
        ChaosSetting.Page<ChaosLibClientOptions> individual = ChaosLibSettings.individualPage();
        if (!individual.groups().isEmpty()) pages.add(page(individual, storage));
        return pages;
    }

    private static OptionPage page(ChaosSetting.Page<ChaosLibClientOptions> page, ChaosSodiumOptionsStorage storage) {
        ImmutableList.Builder<OptionGroup> groups = ImmutableList.builder();
        for (ChaosSetting.Group<ChaosLibClientOptions> group : page.groups()) {
            OptionGroup.Builder groupBuilder = OptionGroup.createBuilder();
            for (ChaosSetting<ChaosLibClientOptions> setting : group.settings()) groupBuilder.add(ChaosSodiumLegacyOptions.option(setting, storage, UnaryOperator.identity()));
            groups.add(groupBuilder.build());
        }
        return new OptionPage(page.title(), groups.build());
    }
}
