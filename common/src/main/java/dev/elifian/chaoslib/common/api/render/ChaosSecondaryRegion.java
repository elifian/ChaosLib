package dev.elifian.chaoslib.common.api.render;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;

/**
 * A second world drawn into a window of the main frame.
 *
 * @param level      world shown in the window
 * @param camera     camera of that world
 * @param modelView  view matrix of the nested pass
 * @param projection projection of the nested pass, oblique near plane included, built for the aspect width / height
 * @param x          left edge of the window in framebuffer pixels, origin at the bottom left
 * @param y          bottom edge of the window in framebuffer pixels
 * @param width      window width in framebuffer pixels
 * @param height     window height in framebuffer pixels
 * @param shape      part of the window that shows the second world, or null for the whole window
 */
@ChaosApi.Since("2.2.0")
public record ChaosSecondaryRegion(ClientLevel level, Camera camera, Matrix4fc modelView, Matrix4fc projection, float partialTick, int x, int y, int width, int height, @Nullable ChaosSecondaryShape shape) {
}
