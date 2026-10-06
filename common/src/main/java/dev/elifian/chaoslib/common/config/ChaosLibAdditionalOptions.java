//#if MC >= 1.21.1
package dev.elifian.chaoslib.common.config;


import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public final class ChaosLibAdditionalOptions {
    @ChaosConfigComment("Make Sodium video settings fill the window instead of a narrow column.")
    public boolean wideSodiumVideoSettings = true;

    @ChaosConfigComment("Reopen Sodium video settings at the scroll position it was left at.")
    public boolean rememberSodiumScrollPosition = true;

    public ChaosLibAdditionalOptions copy() {
        ChaosLibAdditionalOptions copy = new ChaosLibAdditionalOptions();
        copy.wideSodiumVideoSettings = this.wideSodiumVideoSettings;
        copy.rememberSodiumScrollPosition = this.rememberSodiumScrollPosition;
        return copy;
    }
}
//#endif
