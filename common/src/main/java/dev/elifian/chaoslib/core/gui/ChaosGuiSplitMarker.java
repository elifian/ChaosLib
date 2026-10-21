//#file-if MC >= 26.3
package dev.elifian.chaoslib.core.gui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

record ChaosGuiSplitMarker(Runnable job) implements GuiElementRenderState {
    private static final ScreenRectangle BOUNDS = new ScreenRectangle(0, 0, 1, 1);

    @Override
    public void buildVertices(VertexConsumer vertexConsumer) {
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }

    @Override
    public ScreenRectangle scissorArea() {
        return null;
    }

    @Override
    public ScreenRectangle bounds() {
        return BOUNDS;
    }
}
