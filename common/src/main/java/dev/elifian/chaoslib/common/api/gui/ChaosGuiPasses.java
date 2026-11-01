package dev.elifian.chaoslib.common.api.gui;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.client.gui.GuiGraphics;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.core.gui.ChaosGuiSplits;
//#endif

/**
 * Runs GPU work between GUI draws. The job executes on the render thread after everything drawn before the call
 * and before everything drawn after it.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosGuiPasses {
    private ChaosGuiPasses() {
    }

//#if MC >= 26.3
    //$$ public static void insert(GuiGraphics graphics, Runnable job) {
        //$$ ChaosGuiSplits.insert(job);
    //$$ }
//#else
    public static void insert(GuiGraphics graphics, Runnable job) {
        graphics.flush();
        job.run();
    }
//#endif
}
