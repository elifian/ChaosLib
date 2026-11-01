package dev.elifian.chaoslib.common.client.particle;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
//#if MC >= 26.3
//$$ import net.minecraft.client.Minecraft;
//#endif
//#if MC < 26.3
import net.minecraft.client.particle.ParticleRenderType;
//#endif

@ClientOnly
public class ChaosBreakParticle extends SingleQuadParticle {
    private final ResourceLocation texture;
    private final float uo;
    private final float vo;

    public ChaosBreakParticle(ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, BlockState state, BlockPos pos, ResourceLocation texture) {
//#if MC >= 26.3
        //$$ super(level, x, y, z, xSpeed, ySpeed, zSpeed, Minecraft.getInstance().getModelManager().getBlockStateModelSet().getParticleMaterial(state).sprite());
//#else
        super(level, x, y, z, xSpeed, ySpeed, zSpeed);
//#endif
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

//#if MC >= 26.3
    //$$ @Override
    //$$ protected SingleQuadParticle.Layer getLayer() {
        //$$ return ChaosBreakParticles.layerFor(this.texture);
    //$$ }
//#else
    @Override
    public ParticleRenderType getRenderType() {
        return ChaosBreakParticles.renderTypeFor(this.texture);
    }
//#endif
}
