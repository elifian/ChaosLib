package dev.elifian.chaoslib.api.example;

//#if MC < 1.21.1
//$$ import com.mojang.blaze3d.platform.GlStateManager;
//$$ import com.mojang.blaze3d.systems.RenderSystem;
//#endif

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

/** Complete custom entity-shader example with Iris shadow compatibility. */
@ClientOnly
public final class IrisCustomShaderExample {
    private static final ResourceLocation SHADER_ID = ChaosLib.id("example_iris_effect");
    private static @Nullable ShaderInstance shader;

    //#if MC < 1.21.1
    //$$ private static final RenderStateShard.ShaderStateShard SHADER_STATE =
    //$$ new RenderStateShard.ShaderStateShard(() -> shader);
//#endif
    private static final Function<ResourceLocation, RenderType> EFFECT_LAYERS =
            Util.memoize(IrisCustomShaderExample::createEffectLayer);

    private IrisCustomShaderExample() {
    }

    /** Registers the shader described by {@code assets/chaoslib/shaders/core/example_iris_effect.json}. */
    public static void registerShader(ChaosShaderRegistry registry) {
        registry.register(SHADER_ID, DefaultVertexFormat.NEW_ENTITY, loadedShader -> shader = loadedShader);
    }

    /**
     * Renders a model through the custom shader in the normal pass and a cutout layer in the Iris
     * shadow pass.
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

//#if MC >= 1.21.1
        model.renderToBuffer(poseStack, vertices, packedLight, packedOverlay, packedColor);
//#else
        //$$ float a = ((packedColor >> 24) & 0xFF) / 255.0f;
        //$$ float r = ((packedColor >> 16) & 0xFF) / 255.0f;
        //$$ float g = ((packedColor >> 8) & 0xFF) / 255.0f;
        //$$ float b = (packedColor & 0xFF) / 255.0f;
        //$$ model.renderToBuffer(poseStack, vertices, packedLight, packedOverlay, r, g, b, a);
//#endif
    }

    /** Builds the normal-pass layer around the registered custom shader. */
    private static RenderType createEffectLayer(ResourceLocation texture) {
//#if MC >= 1.21.1
        return new EffectRenderType(texture);
    }
//#else
    //$$ RenderStateShard.TransparencyStateShard translucent = new RenderStateShard.TransparencyStateShard(
    //$$ "translucent_transparency",
    //$$ () -> {
    //$$ RenderSystem.enableBlend();
    //$$ RenderSystem.blendFunc(
    //$$ GlStateManager.SourceFactor.SRC_ALPHA,
    //$$ GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
    //$$ },
    //$$ () -> {
    //$$ RenderSystem.disableBlend();
    //$$ RenderSystem.defaultBlendFunc();
    //$$ });
//#endif

//#if MC >= 1.21.1

    /** Keeps Mojang's protected render-state implementation details inside a real RenderType subclass. */
    private static final class EffectRenderType extends RenderType {
        private EffectRenderType(ResourceLocation texture) {
            this(createStates(texture));
        }
//#else
        //$$ RenderType.CompositeState state = RenderType.CompositeState.builder()
        //$$ .setShaderState(SHADER_STATE)
        //$$ .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
        //$$ .setTransparencyState(translucent)
        //$$ .setCullState(new RenderStateShard.CullStateShard(false))
        //$$ .setLightmapState(new RenderStateShard.LightmapStateShard(true))
        //$$ .setOverlayState(new RenderStateShard.OverlayStateShard(true))
        //$$ .createCompositeState(true);
//#endif

        //#if MC >= 1.21.1
        private EffectRenderType(RenderStateShard[] states) {
            super("chaoslib_example_iris_effect", DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS, 1536, true, true,
                    () -> setup(states), () -> clear(states));
        }

        private static RenderStateShard[] createStates(ResourceLocation texture) {
            return new RenderStateShard[]{
                    new ShaderStateShard(() -> shader),
                    new TextureStateShard(texture, false, false),
                    TRANSLUCENT_TRANSPARENCY,
                    NO_CULL,
                    LIGHTMAP,
                    OVERLAY
            };
        }

        private static void setup(RenderStateShard[] states) {
            for (RenderStateShard state : states) {
                state.setupRenderState();
            }
        }

        private static void clear(RenderStateShard[] states) {
            for (int i = states.length - 1; i >= 0; i--) {
                states[i].clearRenderState();
            }
        }
//#else
        //$$ return RenderType.create(
        //$$ "chaoslib_example_iris_effect",
        //$$ DefaultVertexFormat.NEW_ENTITY,
        //$$ VertexFormat.Mode.QUADS,
        //$$ 1536,
        //$$ true,
        //$$ true,
        //$$ state
        //$$ );
//#endif
    }
}
