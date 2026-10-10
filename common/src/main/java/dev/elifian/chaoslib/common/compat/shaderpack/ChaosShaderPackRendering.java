package dev.elifian.chaoslib.common.compat.shaderpack;

import dev.elifian.chaoslib.common.api.render.ChaosShaderPackRenderer;
import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
import java.util.Objects;
import org.jetbrains.annotations.Nullable;

public final class ChaosShaderPackRendering {
    private static volatile @Nullable ChaosShaderPackRenderer renderer;

    private ChaosShaderPackRendering() {
    }

    public static void register(ChaosShaderPackRenderer replacement) {
        renderer = Objects.requireNonNull(replacement, "renderer");
    }

    public static @Nullable ChaosShaderPackRenderer activeRenderer() {
        ChaosShaderPackRenderer current = renderer;
        return current != null && current.isActive() ? current : null;
    }

    public static boolean isShaderPackActive() {
        return IrisCompatInternal.isIrisShaderPackActive() || activeRenderer() != null;
    }
}
