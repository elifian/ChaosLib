package dev.elifian.chaoslib.common.compat.etf;

import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import org.jetbrains.annotations.Nullable;
import traben.entity_texture_features.ETF;
import traben.entity_texture_features.ETFApi;
import traben.entity_texture_features.config.ETFConfig;
import traben.entity_texture_features.features.ETFManager;
import traben.entity_texture_features.features.property_reading.PropertiesRandomProvider;
import traben.entity_texture_features.features.state.ETFEntityRenderState;
import traben.entity_texture_features.features.state.ETFState;
import traben.entity_texture_features.features.texture_handlers.ETFTexture;
import traben.entity_texture_features.utils.ETFEntity;
import traben.entity_texture_features.utils.ETFUtils2;

/**
 * Entity Texture Features 7.2 for the built-in visuals: the texture it picks for a block entity, as its Material and
 * render type mixins pick it for the vanilla renderers, with the glow, enchantment, render type and light it gives the
 * block entity. ETFApi names the variant and the emissive texture but not the rest, and it does not mount the render
 * state that nbt rules and per-type overrides read, so this reads ETFManager, ETFTexture, ETFState and ETFConfig,
 * pinned to 7.2 by {@link EtfCompat}. Render thread only, as ETF's caches are.
 */
@ClientOnly
final class EtfTextures implements ChaosVanillaTextures {
    static final EtfTextures INSTANCE = new EtfTextures();

    // Whether a texture has a properties file: its rules are tested again over time, numbered variants never change.
    private final Map<ResourceLocation, Boolean> changing = new HashMap<>();

    private EtfTextures() {
    }

    @Override
    public @Nullable Look look(BlockEntity blockEntity, ResourceLocation texture) {
        ETFEntityRenderState state = ETFEntityRenderState.forEntity((ETFEntity) blockEntity);
        ETFState.mount(state);
        // ETF's skull renderer patches the glowing pixels out of the head texture so its glow layer does not fight it;
        // the other renderers draw the texture whole.
        boolean skull = blockEntity instanceof SkullBlockEntity;
        ETFState.allowTexturePatching = skull;
        try {
            ETFTexture chosen = ETFManager.getInstance().getETFTextureVariant(texture, state);
            if (skull) chosen.assertPatchedTextures();
            // Puts the shared texture into its plain state, which the identifiers of the current state read: block
            // entities never blink.
            ResourceLocation drawn = chosen.getTextureIdentifier(state);
            ETFConfig config = ETF.config().getConfig();
            boolean glows = chosen.isEmissive() && config.canDoEmissiveTextures();
            // The properties file of the type's textures sets the override; the first variant lookup reads it.
            ETFConfig.RenderLayerOverride override = config.entityRenderLayerOverrides.getNullable(state.entityKey());
            return EtfRules.look(texture, drawn, glows ? chosen.getEmissiveIdentifierOfCurrentState() : null, ETFState.canRenderInBrightMode(), chosen.getEnchantIdentifierOfCurrentState(), EtfRules.layer(override == null ? null : override.name()));
        } finally {
            ETFState.allowTexturePatching = false;
            ETFState.unMount();
        }
    }

    // ETF's block entity dispatcher mixin hands the renderer this light.
    @Override
    public int light(BlockEntity blockEntity, int packedLight) {
        return ETF.config().getConfig().getLightOverrideBE(packedLight, ETFEntityRenderState.forEntity((ETFEntity) blockEntity));
    }

    @Override
    public boolean changes(ResourceLocation texture) {
        return this.changing.computeIfAbsent(texture, EtfTextures::hasRules);
    }

    // ETFTextureVariator.checkIfShouldExpireEntity: the tick ETF forgets the variant it picked for the block entity.
    @Override
    public boolean due(BlockEntity blockEntity) {
        ETFConfig.UpdateFrequency frequency = ETF.config().getConfig().textureUpdateFrequency_V2;
        return switch (frequency) {
            case Never -> false;
            case Instant -> true;
            default -> EtfRules.expires(blockEntity.getLevel().getGameTime(), ((ETFEntity) blockEntity).etf$getUuid().hashCode(), frequency.getDelay());
        };
    }

    @Override
    public void clear() {
        this.changing.clear();
    }

    // ETFTextureVariator.of: a properties file next to the texture makes it vary by rules.
    private static boolean hasRules(ResourceLocation texture) {
        return ETFApi.getVariantSupplierOrNull(ETFUtils2.replaceIdentifier(texture, ".png", ".properties"), texture, "skins", "textures") instanceof PropertiesRandomProvider;
    }
}
