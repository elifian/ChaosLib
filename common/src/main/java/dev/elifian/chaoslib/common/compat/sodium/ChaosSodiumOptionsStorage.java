package dev.elifian.chaoslib.common.compat.sodium;

import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.config.ChaosLibClientOptions;
import dev.elifian.chaoslib.common.config.ChaosLibSettings;

import dev.elifian.chaoslib.common.platform.ClientOnly;
//#if MC < 1.21.1
import me.jellysquid.mods.sodium.client.gui.options.storage.OptionStorage;
//#endif

@ClientOnly
//#if MC >= 1.21.1
//$$ final class ChaosSodiumOptionsStorage {
//#else
public final class ChaosSodiumOptionsStorage implements OptionStorage<ChaosLibClientOptions> {
//#endif
    private final ChaosLibClientOptions data = ChaosLibClientConfig.get();

//#if MC >= 1.21.1
    //$$ ChaosLibClientOptions getData() {
        //$$ return this.data;
    //$$ }
//$$
    //$$ void save() {
        //$$ ChaosLibSettings.save(this.data);
    //$$ }
//#else
    @Override
    public ChaosLibClientOptions getData() {
        return this.data;
    }

    @Override
    public void save() {
        ChaosLibSettings.save(this.data);
    }
//#endif
}
