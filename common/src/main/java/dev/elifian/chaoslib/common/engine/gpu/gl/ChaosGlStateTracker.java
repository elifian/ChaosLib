//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL45;

@ClientOnly
public final class ChaosGlStateTracker {
    private static int clipControlSupport = -1;
    private static boolean depthTest;
    private static boolean depthMask = true;
    private static int depthFunc = GL11.GL_LESS;
    private static boolean cull;
    private static int cullFace = GL11.GL_BACK;
    private static boolean blend;
    private static int blendSrcRgb = GL11.GL_ONE;
    private static int blendDstRgb = GL11.GL_ZERO;
    private static int blendSrcAlpha = GL11.GL_ONE;
    private static int blendDstAlpha = GL11.GL_ZERO;
    private static boolean hasIndexedBlends;
    private static boolean scissor;
    private static int viewportX;
    private static int viewportY;
    private static int viewportWidth;
    private static int viewportHeight;
    private static int clipOrigin = GL20.GL_LOWER_LEFT;
    private static int clipDepthMode = GL45.GL_NEGATIVE_ONE_TO_ONE;

    private ChaosGlStateTracker() {
    }

    public static void depthTest(boolean enabled) {
        depthTest = enabled;
    }

    public static void depthMask(boolean enabled) {
        depthMask = enabled;
    }

    public static void depthFunc(int function) {
        depthFunc = function;
    }

    public static void cull(boolean enabled) {
        cull = enabled;
    }

    public static void blend(boolean enabled) {
        blend = enabled;
    }

    public static void blendFunc(int source, int destination) {
        blendFuncSeparate(source, destination, source, destination);
    }

    public static void blendFuncSeparate(int sourceRgb, int destinationRgb, int sourceAlpha, int destinationAlpha) {
        blendSrcRgb = sourceRgb;
        blendDstRgb = destinationRgb;
        blendSrcAlpha = sourceAlpha;
        blendDstAlpha = destinationAlpha;
    }

    static void indexedBlendsSet() {
        hasIndexedBlends = true;
    }

    /** Per-attachment blend calls bypass the host's blend cache; the global calls put every attachment back under it. */
    static void dropIndexedBlends() {
        if (!hasIndexedBlends) return;
        hasIndexedBlends = false;
        if (blend) GL11.glEnable(GL11.GL_BLEND);
        else GL11.glDisable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
    }

    public static void scissor(boolean enabled) {
        scissor = enabled;
    }

    public static void viewport(int x, int y, int width, int height) {
        viewportX = x;
        viewportY = y;
        viewportWidth = width;
        viewportHeight = height;
    }

    static void cullFace(int mode) {
        GL11.glCullFace(mode);
        cullFace = mode;
    }

    static void clipControl(int origin, int depthModeValue) {
        if (!hasClipControl()) return;
        if (origin == clipOrigin && depthModeValue == clipDepthMode) return;
        GL45.glClipControl(origin, depthModeValue);
        clipOrigin = origin;
        clipDepthMode = depthModeValue;
    }

    static boolean hasClipControl() {
        if (clipControlSupport < 0) clipControlSupport = GL.getCapabilities().glClipControl != 0 ? 1 : 0;
        return clipControlSupport == 1;
    }

    static boolean depthTest() {
        return depthTest;
    }

    static boolean depthMask() {
        return depthMask;
    }

    static int depthFunc() {
        return depthFunc;
    }

    static boolean cull() {
        return cull;
    }

    static int cullFace() {
        return cullFace;
    }

    static boolean blend() {
        return blend;
    }

    static int blendSrcRgb() {
        return blendSrcRgb;
    }

    static int blendDstRgb() {
        return blendDstRgb;
    }

    static int blendSrcAlpha() {
        return blendSrcAlpha;
    }

    static int blendDstAlpha() {
        return blendDstAlpha;
    }

    static boolean scissor() {
        return scissor;
    }

    static int viewportX() {
        return viewportX;
    }

    static int viewportY() {
        return viewportY;
    }

    static int viewportWidth() {
        return viewportWidth;
    }

    static int viewportHeight() {
        return viewportHeight;
    }

    static int clipOrigin() {
        return clipOrigin;
    }

    static int clipDepthMode() {
        return clipDepthMode;
    }
}
