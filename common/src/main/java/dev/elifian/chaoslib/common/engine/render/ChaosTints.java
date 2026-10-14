package dev.elifian.chaoslib.common.engine.render;

import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;

public final class ChaosTints {
    private ChaosTints() {
    }

    public static int multiply(int a, int b) {
        if (b == ChaosShaderEffect.NO_TINT) {
            return a;
        }
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int product = ((a >>> shift) & 0xFF) * ((b >>> shift) & 0xFF) / 255;
            result |= product << shift;
        }
        return result;
    }
}
