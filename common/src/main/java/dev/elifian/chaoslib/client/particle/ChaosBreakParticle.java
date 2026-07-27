package dev.elifian.chaoslib.client.particle;

import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block break particle drawn from a standalone texture instead of a block atlas sprite.
 *
 * <p>Vanilla's {@code TerrainParticle} can only sample the atlas, which rules out textures that are
 * produced or downloaded at runtime. This behaves the same otherwise -- same quarter-sprite patch,
 * same gravity and dimming -- but binds its own texture, so the particles match whatever the block
 * is actually rendered with.</p>
 */
@ClientOnly
public class ChaosBreakParticle extends SingleQuadParticle {
    private final ResourceLocation texture;
    private final float uo;
    private final float vo;

    public ChaosBreakParticle(ClientLevel level, double x, double y, double z,
                              double xSpeed, double ySpeed, double zSpeed,
                              BlockState state, BlockPos pos, ResourceLocation texture) {
        super(level, x, y, z, xSpeed, ySpeed, zSpeed);
        this.texture = texture;
        this.gravity = 1.0f;
        this.rCol = 0.6f;
        this.gCol = 0.6f;
        this.bCol = 0.6f;
        this.quadSize /= 2.0f;
        this.uo = this.random.nextFloat() * 3.0f;
        this.vo = this.random.nextFloat() * 3.0f;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ChaosBreakParticles.renderTypeFor(this.texture);
    }

    @Override
    protected float getU0() {
        return (this.uo + 1.0f) / 4.0f;
    }

    @Override
    protected float getU1() {
        return this.uo / 4.0f;
    }

    @Override
    protected float getV0() {
        return this.vo / 4.0f;
    }

    @Override
    protected float getV1() {
        return (this.vo + 1.0f) / 4.0f;
    }
}
