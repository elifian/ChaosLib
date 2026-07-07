package dev.elifian.chaoslib.renderer.block;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ChaosBlockEntityRenderFrameClock {
    private static int frameId = 1;

    private ChaosBlockEntityRenderFrameClock() {
    }

    public static void beginFrame() {
        frameId++;
        if (frameId == 0) {
            frameId = 1;
        }
    }

    public static int frameId() {
        return frameId;
    }
}
