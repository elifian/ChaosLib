package dev.elifian.chaoslib.common.api.example.block;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.particle.ChaosBlockParticles;
import dev.elifian.chaoslib.common.api.particle.ChaosBreakParticleProvider;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Reference always-lit retained block, placeable as {@code chaoslib:example_retained_lamp} (blue light) and
 * {@code chaoslib:example_retained_white_lamp} (white light that takes the colour of stained glass it passes
 * through). A single static cube whose {@link ChaosShaderEffects#GLOW} effect keeps its texture at full
 * brightness regardless of world light; {@code lightLevel} on its {@link Properties} makes it an actual
 * vanilla light source.
 */
public class RetainedLampExample extends Block implements ChaosRetainedBlock, ChaosBreakParticleProvider {
    /** Blue light derived from the lamp texture's average colour, brightness-normalised to full strength. */
    public static final int BLUE_LIGHT = 0x4688FF;
    /** Neutral light; stained glass on its path filters it into the glass colour. */
    public static final int WHITE_LIGHT = 0xFFFFFF;

    /** Texture of the blue lamp. */
    public static final ResourceLocation BLUE_TEXTURE = ChaosLib.id("textures/block/example_retained_lamp.png");
    /** Texture of the white lamp. */
    public static final ResourceLocation WHITE_TEXTURE =
            ChaosLib.id("textures/block/example_retained_white_lamp.png");

    private static final ResourceLocation MODEL = ChaosLib.id("geo/example_retained_lamp.geo.json");
    private static final float BOUNDING_RADIUS = 0.9f;
    private static final ChaosShaderEffect.Applied GLOW = ChaosShaderEffects.GLOW.with(1.0f);

    private final int lightColor;
    private final ResourceLocation texture;
    private final ChaosRetainedAppearance appearance;

    public RetainedLampExample(Properties properties, int lightColor, ResourceLocation texture) {
        super(properties);
        this.lightColor = lightColor;
        this.texture = texture;
        this.appearance = ChaosRetainedAppearance.solidCube(MODEL, texture, BOUNDING_RADIUS);
    }

    @Override
    public @Nullable ResourceLocation getBreakParticleTexture(BlockState state, BlockGetter level, BlockPos pos) {
        return ChaosBlockParticles.breakTexture(this.texture);
    }

    @Override
//#if MC >= 1.21.1
    protected RenderShape getRenderShape(BlockState state) {
//#else
    //$$ public RenderShape getRenderShape(BlockState state) {
//#endif
        return RenderShape.INVISIBLE;
    }

    @Override
    public ChaosRetainedAppearance getAppearance(BlockState state) {
        return this.appearance;
    }

    @Override
    public int getLightColor(BlockState state) {
        return this.lightColor;
    }

    @Override
    public ChaosShaderEffect.@Nullable Applied getShaderEffect(BlockState state) {
        return GLOW;
    }
}
