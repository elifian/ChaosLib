package dev.elifian.chaoslib.common.compat.sodium;

import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.config.ChaosLibClientOptions;

import dev.elifian.chaoslib.common.platform.ClientOnly;
//#if MC < 1.21.1
//$$ import me.jellysquid.mods.sodium.client.gui.options.storage.OptionStorage;
//#endif

@ClientOnly
//#if MC >= 1.21.1
final class ChaosSodiumOptionsStorage {
//#else
//$$ public final class ChaosSodiumOptionsStorage implements OptionStorage<ChaosLibClientOptions> {
//#endif
    private final ChaosLibClientOptions data = ChaosLibClientConfig.get().copy();

//#if MC >= 1.21.1
    ChaosLibClientOptions getData() {
//#else
    //$$ @Override
    //$$ public ChaosLibClientOptions getData() {
//#endif
        return this.data;
    }

//#if MC >= 1.21.1
    void save() {
//#else
    //$$ @Override
    //$$ public void save() {
//#endif
        ChaosLibClientConfig.apply(this.data);
    }
}
