package dev.elifian.chaoslib.compat.embeddium;

import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.config.ChaosLibClientOptions;
import me.jellysquid.mods.sodium.client.gui.options.storage.OptionStorage;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class ChaosEmbeddiumOptionsStorage implements OptionStorage<ChaosLibClientOptions> {
    private final ChaosLibClientOptions data = ChaosLibClientConfig.get().copy();

    @Override
    public ChaosLibClientOptions getData() {
        return this.data;
    }

    @Override
    public void save() {
        ChaosLibClientConfig.apply(this.data);
    }
}
