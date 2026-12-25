package dev.elifian.chaoslib.common.compat.etf;

import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Layer;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Look;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** What ChaosLib makes of ETF's answers, kept apart from ETF's classes so it is decided the same way everywhere. */
final class EtfRules {
    private EtfRules() {
    }

    /** Whether ChaosLib can read this ETF version; 7.2 keeps the internals {@link EtfTextures} reads on every Minecraft version. */
    static boolean supports(String version) {
        return version.startsWith("7.2.");
    }

    /**
     * How a block entity with {@code texture} looks under ETF, or null when ETF leaves it alone, as its Material mixin
     * does unless the texture varies, glows or is enchanted, and its render layer mixin unless the type overrides the
     * render type.
     */
    static @Nullable Look look(ResourceLocation texture, ResourceLocation drawn, @Nullable ResourceLocation glow, boolean brightGlow, @Nullable ResourceLocation enchant, Layer layer) {
        if (drawn.equals(texture) && glow == null && enchant == null && layer == Layer.VANILLA) return null;
        return new Look(drawn, glow, glow != null && brightGlow, enchant, layer);
    }

    /**
     * The render type of ETFState.modifyRenderLayerIfRequired for the name of an ETFConfig.RenderLayerOverride, null for
     * none. ETF for 26.3 draws translucent_cull with entityTranslucent, which does not cull.
     */
    static Layer layer(@Nullable String override) {
        if (override == null) return Layer.VANILLA;
        return switch (override) {
            case "TRANSLUCENT" -> Layer.TRANSLUCENT;
            //#if MC >= 26.3
            //$$ case "TRANSLUCENT_CULL" -> Layer.TRANSLUCENT;
            //#else
            case "TRANSLUCENT_CULL" -> Layer.TRANSLUCENT_CULL;
            //#endif
            case "END" -> Layer.END_GATEWAY;
            case "OUTLINE" -> Layer.OUTLINE;
            default -> throw new IllegalArgumentException("Unknown ETF render layer override " + override);
        };
    }

    /**
     * ETFTextureVariator.checkIfShouldExpireEntity for a timed update frequency: the game tick on which ETF picks the
     * variant of a block entity again, spread over {@code delay} ticks by its UUID.
     */
    static boolean expires(long gameTime, int uuidHash, int delay) {
        return (int) (gameTime % delay) == Math.abs(uuidHash) % delay;
    }
}
