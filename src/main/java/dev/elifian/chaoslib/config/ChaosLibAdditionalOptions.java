package dev.elifian.chaoslib.config;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ChaosLibAdditionalOptions {
    public boolean wideSodiumVideoSettings = true;

    public ChaosLibAdditionalOptions copy() {
        ChaosLibAdditionalOptions copy = new ChaosLibAdditionalOptions();
        copy.wideSodiumVideoSettings = this.wideSodiumVideoSettings;
        return copy;
    }
}
