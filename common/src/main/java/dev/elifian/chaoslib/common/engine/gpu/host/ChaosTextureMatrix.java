//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.host;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

@ClientOnly
public final class ChaosTextureMatrix {
    private static final Matrix4f MATRIX = new Matrix4f();

    private ChaosTextureMatrix() {
    }

    public static Matrix4fc get() {
        return MATRIX;
    }

    public static void set(Matrix4fc matrix) {
        MATRIX.set(matrix);
    }
}
