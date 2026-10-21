package dev.elifian.chaoslib.common.api.gui;

import dev.elifian.chaoslib.common.api.ChaosApi;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.core.gui.ChaosGuiSplits;
//#endif
import net.minecraft.client.gui.GuiGraphics;

/**
 * Runs GPU work between GUI draws. The job executes on the render thread after everything drawn before the call
 * and before everything drawn after it.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosGuiPasses {
    private ChaosGuiPasses() {
    }

    public static void insert(GuiGraphics graphics, Runnable job) {
//#if MC >= 26.3
        //$$ ChaosGuiSplits.insert(job);
//#else
        graphics.flush();
        job.run();
//#endif
    }
}
