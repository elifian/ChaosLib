package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL40;

@ClientOnly
public final class ChaosGlInterop {
    private static boolean drawsPatches;

    private ChaosGlInterop() {
    }

    public static int drawMode(int mode) {
        return drawsPatches && mode == GL11.GL_TRIANGLES ? GL40.GL_PATCHES : mode;
    }

    public static void forgetBoundPipeline() {
        drawsPatches = false;
    }

    static void setDrawsPatches(boolean patches) {
        if (patches && !drawsPatches) {
            GL40.glPatchParameteri(GL40.GL_PATCH_VERTICES, 3);
        }
        drawsPatches = patches;
    }

    public static int id(ChaosGpuResource resource) {
        return resource instanceof ChaosGlResource glResource ? glResource.id : 0;
    }

    public static ChaosGpuPipeline wrapProgram(int program, String label) {
        return new ChaosGlPipeline(executor(), label, program, false, false, null, false);
    }

    public static ChaosGpuTexture wrapTexture(int texture, String label) {
        return executor().foreignTexture(texture, label);
    }

    private static ChaosGlExecutor executor() {
        if (ChaosGpu.executor().unwrap() instanceof ChaosGlExecutor executor) {
            return executor;
        }
        throw new IllegalStateException("OpenGL interop requires the OpenGL executor");
    }
}
