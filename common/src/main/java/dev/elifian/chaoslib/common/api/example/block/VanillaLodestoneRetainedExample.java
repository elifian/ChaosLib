package dev.elifian.chaoslib.common.api.example.block;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearanceProvider;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Retained drawing for the vanilla lodestone, whose class ChaosLib does not own: a glowing lamp replaces its model
 * while the retained engine runs; with the engine off the vanilla lodestone is back.
 */
public final class VanillaLodestoneRetainedExample implements ChaosRetainedAppearanceProvider {
    private static final ResourceLocation MODEL = ChaosLib.id("geo/example_retained_lamp.geo.json");
    private static final ChaosShaderEffect.Applied GLOW = ChaosShaderEffects.GLOW.with(1.0f);
    private final ChaosRetainedAppearance appearance = ChaosRetainedAppearance.solidCube(MODEL, RetainedLampExample.BLUE_TEXTURE, 0.9f);

    @Override
    public ChaosRetainedAppearance getAppearance(BlockState state) {
        return this.appearance;
    }

    @Override
    public ChaosShaderEffect.Applied getShaderEffect(BlockState state) {
        return GLOW;
    }
}
