//#file-if MC < 26.3
package dev.elifian.chaoslib.common.api.example;


import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.iris.IrisCompat;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.render.ChaosShaderRegistry;
import net.minecraft.Util;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;
//#if MC < 1.21.1
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
//#endif

/**
 * Custom entity shader that also draws into the Iris shadow map.
 *
 * @deprecated Iris support is no longer developed; ChaosLib only supports Avel from now on.
 */
@Deprecated
@ClientOnly
public final class IrisCustomShaderExample {
    private static final ResourceLocation SHADER_ID = ChaosLib.id("example_iris_effect");
    private static @Nullable ShaderInstance shader;

//#if MC < 1.21.1
    private static final RenderStateShard.ShaderStateShard SHADER_STATE = new RenderStateShard.ShaderStateShard(() -> shader);
//#endif

    private static final Function<ResourceLocation, RenderType> EFFECT_LAYERS = Util.memoize(IrisCustomShaderExample::createEffectLayer);

    private IrisCustomShaderExample() {
    }

    public static void registerShader(ChaosShaderRegistry registry) {
        registry.register(SHADER_ID, DefaultVertexFormat.NEW_ENTITY, loadedShader -> shader = loadedShader);
    }

    public static void renderModel(Model model, PoseStack poseStack, MultiBufferSource buffers, ResourceLocation texture, int packedLight, int packedOverlay, int packedColor) {
        RenderType normalLayer = EFFECT_LAYERS.apply(texture);
        RenderType shadowLayer = RenderType.entityCutoutNoCull(texture);
        RenderType activeLayer = IrisCompat.wrapEntityRenderLayer(normalLayer, shadowLayer);
        renderToBuffer(model, poseStack, buffers.getBuffer(activeLayer), packedLight, packedOverlay, packedColor);
    }

//#if MC >= 1.21.1
    //$$ private static void renderToBuffer(Model model, PoseStack poseStack, VertexConsumer vertices, int packedLight, int packedOverlay, int packedColor) {
        //$$ model.renderToBuffer(poseStack, vertices, packedLight, packedOverlay, packedColor);
    //$$ }
//$$
    //$$ private static RenderType createEffectLayer(ResourceLocation texture) {
        //$$ return new EffectRenderType(texture);
    //$$ }
//$$
    //$$ private static final class EffectRenderType extends RenderType {
        //$$ private EffectRenderType(ResourceLocation texture) {
            //$$ this(createStates(texture));
        //$$ }
//$$
        //$$ private EffectRenderType(RenderStateShard[] states) {
            //$$ super("chaoslib_example_iris_effect", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, true, () -> setup(states), () -> clear(states));
        //$$ }
//$$
        //$$ private static RenderStateShard[] createStates(ResourceLocation texture) {
            //$$ return new RenderStateShard[]{new ShaderStateShard(() -> shader), new TextureStateShard(texture, false, false), TRANSLUCENT_TRANSPARENCY, NO_CULL, LIGHTMAP, OVERLAY};
        //$$ }
//$$
        //$$ private static void setup(RenderStateShard[] states) {
            //$$ for (RenderStateShard state : states) state.setupRenderState();
        //$$ }
//$$
        //$$ private static void clear(RenderStateShard[] states) {
            //$$ for (int i = states.length - 1; i >= 0; i--) states[i].clearRenderState();
        //$$ }
    //$$ }
//#else
    private static void renderToBuffer(Model model, PoseStack poseStack, VertexConsumer vertices, int packedLight, int packedOverlay, int packedColor) {
        float alpha = ((packedColor >> 24) & 0xFF) / 255.0f;
        float red = ((packedColor >> 16) & 0xFF) / 255.0f;
        float green = ((packedColor >> 8) & 0xFF) / 255.0f;
        float blue = (packedColor & 0xFF) / 255.0f;
        model.renderToBuffer(poseStack, vertices, packedLight, packedOverlay, red, green, blue, alpha);
    }

    private static RenderType createEffectLayer(ResourceLocation texture) {
        RenderStateShard.TransparencyStateShard translucent = new RenderStateShard.TransparencyStateShard("translucent_transparency", IrisCustomShaderExample::enableTranslucency, IrisCustomShaderExample::disableTranslucency);
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(SHADER_STATE)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(translucent)
                .setCullState(new RenderStateShard.CullStateShard(false))
                .setLightmapState(new RenderStateShard.LightmapStateShard(true))
                .setOverlayState(new RenderStateShard.OverlayStateShard(true))
                .createCompositeState(true);
        return RenderType.create("chaoslib_example_iris_effect", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, true, state);
    }

    private static void enableTranslucency() {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
    }

    private static void disableTranslucency() {
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
    }
//#endif
}
