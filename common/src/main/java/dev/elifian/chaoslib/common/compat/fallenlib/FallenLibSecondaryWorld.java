//#file-if MC < 26.3
package dev.elifian.chaoslib.common.compat.fallenlib;

import dev.elifian.chaoslib.common.api.render.ChaosSecondaryRegion;
import dev.elifian.chaoslib.common.api.render.ChaosSecondaryShape;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import studio.thefallen.elifian.common.api.portalview.client.SecondaryWorldHooks;

final class FallenLibSecondaryWorld implements SecondaryWorldHooks {

    static void install() {
        SecondaryWorldHooks.Holder.install(new FallenLibSecondaryWorld());
    }

    @Override
    public void enter(ClientLevel level, int width, int height) {
        ChaosEngine.enter(level);
    }

    @Override
    public void exit() {
        ChaosEngine.exit();
    }

    @Override
    public void release(ClientLevel level) {
        ChaosEngine.release(level);
    }

    @Override
    public boolean isSuppressed() {
        return !ChaosShaderPackRendering.isSecondaryWorldSupported();
    }

    @Override
    public boolean drawsInFrame() {
        return ChaosShaderPackRendering.isShaderPackLoaded() && ChaosShaderPackRendering.isSecondaryWorldSupported();
    }

    @Override
    public void registerRegionPass(RegionPass pass) {
        ChaosShaderPackRendering.registerSecondaryRegionPass(pass::render);
    }

    @Override
    public void registerRegionOverlay(RegionOverlay overlay) {
        ChaosShaderPackRendering.registerSecondaryRegionOverlay(overlay::draw);
    }

    @Override
    public boolean enterRegion(ClientLevel level, Camera camera, Matrix4f modelView, Matrix4f projection, float partialTick, int x, int y, int width, int height, @Nullable RegionShape shape) {
        ChaosSecondaryShape secondaryShape = shape == null ? null : new ChaosSecondaryShape(shape.screenToSurface(), shape.isOval(), shape.mask(), shape.flipsMask());
        return ChaosShaderPackRendering.enterSecondaryRegion(new ChaosSecondaryRegion(level, camera, modelView, projection, partialTick, x, y, width, height, secondaryShape));
    }

    @Override
    public void exitRegion() {
        ChaosShaderPackRendering.exitSecondaryRegion();
    }
}
