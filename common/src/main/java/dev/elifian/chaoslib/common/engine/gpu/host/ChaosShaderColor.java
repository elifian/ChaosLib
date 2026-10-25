//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.host;

import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public final class ChaosShaderColor {
    private static final float[] COLOR = {1.0f, 1.0f, 1.0f, 1.0f};

    private ChaosShaderColor() {
    }

    public static float[] get() {
        return COLOR;
    }

    public static void set(float red, float green, float blue, float alpha) {
        COLOR[0] = red;
        COLOR[1] = green;
        COLOR[2] = blue;
        COLOR[3] = alpha;
    }
}
