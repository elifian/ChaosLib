package dev.elifian.chaoslib.common.engine.block.vanilla;

import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * The texture a vanilla block entity model draws with, asked by the built-in visuals so a mod that picks textures per
 * block entity (compat/etf) can answer; {@link #VANILLA} keeps the texture the renderer names. Textures are ids of
 * whole files, textures/....png, as the renderer's sprite or texture names them. Render thread only.
 */
@ClientOnly
public interface ChaosVanillaTextures {
    ChaosVanillaTextures VANILLA = new ChaosVanillaTextures() {
        @Override
        public @Nullable Look look(BlockEntity blockEntity, ResourceLocation texture) {
            return null;
        }

        @Override
        public int light(BlockEntity blockEntity, int packedLight) {
            return packedLight;
        }

        @Override
        public boolean changes(ResourceLocation texture) {
            return false;
        }

        @Override
        public boolean due(BlockEntity blockEntity) {
            return false;
        }

        @Override
        public void clear() {
        }
    };

    /** What the block entity draws in place of the named texture; null draws that texture itself, from its atlas sprite if it has one. */
    @Nullable Look look(BlockEntity blockEntity, ResourceLocation texture);

    /**
     * The packed light the block entity is drawn with when the world lights it with {@code packedLight}; a mod that sets
     * its own light for the type answers that.
     */
    int light(BlockEntity blockEntity, int packedLight);

    /** Whether the look of a block entity drawing the texture can change while nothing about the block entity does. */
    boolean changes(ResourceLocation texture);

    /** Whether to ask a block entity whose texture {@link #changes} for its look again this game tick. */
    boolean due(BlockEntity blockEntity);

    /** Forgets what was read from the resources, after a resource reload. */
    void clear();

    /**
     * How a texture mod has a block entity drawn, as it would have the renderer draw it.
     *
     * @param texture whole texture file the model's UVs span
     * @param glow texture of the same layout whose colour lies over the model by its alpha and glows; null for none
     * @param brightGlow whether the glow is drawn unshaded, as a beacon beam is, rather than at full light with entity shading
     * @param enchant texture of the same layout laid over the model where its alpha reaches 0.1, lit as the model, with the
     *                enchantment glint over those texels; null for none
     * @param layer the render type the mod draws the model with in place of the renderer's
     */
    record Look(ResourceLocation texture, @Nullable ResourceLocation glow, boolean brightGlow, @Nullable ResourceLocation enchant, Layer layer) {
    }

    /** A render type a texture mod puts in place of the renderer's: Entity Texture Features' RenderLayerOverride. */
    enum Layer {
        /** The renderer's own render type. */
        VANILLA,
        /** entityTranslucent: blended over what lies behind, faces seen from both sides. */
        TRANSLUCENT,
        /** entityTranslucentCull: blended, back faces culled. */
        TRANSLUCENT_CULL,
        /** endGateway: the end gateway's starfield in screen space in place of the texture. */
        END_GATEWAY,
        /** outline: the flat silhouette the game's outline render type draws, see {@link ChaosShaderEffect.Builder#outline}. */
        OUTLINE
    }
}
