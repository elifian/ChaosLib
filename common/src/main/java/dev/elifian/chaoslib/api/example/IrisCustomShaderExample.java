package dev.elifian.chaoslib.api.example;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.iris.IrisCompat;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.platform.render.ChaosShaderRegistry;
import net.minecraft.Util;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * Complete custom entity-shader example with Iris shadow compatibility.
 *
 * <p>The normal pass uses {@code example_iris_effect}, whose fragment shader changes the sampled
 * texture color. A translucent custom layer is unsuitable for the shadow map, so
 * {@link #renderModel} supplies a second, depth-writing layer to {@link IrisCompat}. Iris selects
 * that layer only while rendering shadows and keeps the custom shader everywhere else.</p>
 */
@ClientOnly
public final class IrisCustomShaderExample {
    private static final ResourceLocation SHADER_ID = ChaosLib.id("example_iris_effect");
    private static @Nullable ShaderInstance shader;

    private static final RenderStateShard.ShaderStateShard SHADER_STATE =
            new RenderStateShard.ShaderStateShard(() -> shader);
    private static final Function<ResourceLocation, RenderType> EFFECT_LAYERS =
            Util.memoize(IrisCustomShaderExample::createEffectLayer);

    private IrisCustomShaderExample() {
    }

    /**
     * Registers the shader described by
     * {@code assets/chaoslib/shaders/core/example_iris_effect.json}.
     *
     * <p>The registry loads the shader again after a resource reload and replaces this reference.
     * Existing render layers read the field through {@link #SHADER_STATE}, so they immediately use
     * the reloaded instance without rebuilding their cached composite state.</p>
     */
    public static void registerShader(ChaosShaderRegistry registry) {
        registry.register(SHADER_ID, DefaultVertexFormat.NEW_ENTITY, loadedShader -> shader = loadedShader);
    }

    /**
     * Renders a model through the custom shader in the normal pass and a cutout layer in the Iris
     * shadow pass.
     *
     * <p>This is the integration point used by a custom entity, armor, clothing, or item renderer.
     * Both layers consume {@link DefaultVertexFormat#NEW_ENTITY}, so the same model vertices can be
     * submitted to whichever layer {@link IrisCompat} selects for the current pass.</p>
     */
    public static void renderModel(
            Model model,
            PoseStack poseStack,
            MultiBufferSource buffers,
            ResourceLocation texture,
            int packedLight,
            int packedOverlay,
            int packedColor
    ) {
        RenderType normalLayer = EFFECT_LAYERS.apply(texture);
        RenderType shadowLayer = RenderType.entityCutoutNoCull(texture);
        RenderType activeLayer = IrisCompat.wrapEntityRenderLayer(normalLayer, shadowLayer);
        VertexConsumer vertices = buffers.getBuffer(activeLayer);

        model.renderToBuffer(poseStack, vertices, packedLight, packedOverlay, packedColor);
    }

    /**
     * Builds the normal-pass layer around the registered custom shader.
     *
     * <p>The shader state is evaluated when the layer starts drawing. Texture, lightmap, overlay,
     * blending, and vertex format match the data written by {@link Model#renderToBuffer}.</p>
     */
    private static RenderType createEffectLayer(ResourceLocation texture) {
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(SHADER_STATE)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                .setCullState(RenderStateShard.NO_CULL)
                .setLightmapState(RenderStateShard.LIGHTMAP)
                .setOverlayState(RenderStateShard.OVERLAY)
                .createCompositeState(true);

        return RenderType.create(
                "chaoslib_example_iris_effect",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1536,
                true,
                true,
                state
        );
    }
}
