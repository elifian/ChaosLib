package dev.elifian.chaoslib.common.client.particle;


import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
//#if MC < 26.3
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
//#endif
//#if MC >= 26.3
//$$ import net.minecraft.client.particle.SingleQuadParticle;
//$$ import net.minecraft.client.renderer.RenderPipelines;
//#else
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureManager;
//#endif

@ClientOnly
public final class ChaosBreakParticles {
//#if MC >= 26.3
    //$$ private static final Map<ResourceLocation, SingleQuadParticle.Layer> LAYERS = new ConcurrentHashMap<>();
//#else
    private static final Map<ResourceLocation, ParticleRenderType> RENDER_TYPES = new ConcurrentHashMap<>();
//#endif

    private ChaosBreakParticles() {
    }

    public static void spawnDestroyEffects(ClientLevel level, BlockPos pos, BlockState state, ResourceLocation texture) {
        VoxelShape shape = state.getShape(level, pos);
        shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> {
            double sizeX = Math.min(1.0d, maxX - minX);
            double sizeY = Math.min(1.0d, maxY - minY);
            double sizeZ = Math.min(1.0d, maxZ - minZ);
            int countX = Math.max(2, Mth.ceil(sizeX / 0.25d));
            int countY = Math.max(2, Mth.ceil(sizeY / 0.25d));
            int countZ = Math.max(2, Mth.ceil(sizeZ / 0.25d));

            for (int x = 0; x < countX; x++) {
                for (int y = 0; y < countY; y++) {
                    for (int z = 0; z < countZ; z++) {
                        double offsetX = ((double) x + 0.5d) / countX;
                        double offsetY = ((double) y + 0.5d) / countY;
                        double offsetZ = ((double) z + 0.5d) / countZ;
                        double localX = offsetX * sizeX + minX;
                        double localY = offsetY * sizeY + minY;
                        double localZ = offsetZ * sizeZ + minZ;
                        Minecraft.getInstance().particleEngine.add(new ChaosBreakParticle(level, pos.getX() + localX, pos.getY() + localY, pos.getZ() + localZ, offsetX - 0.5d, offsetY - 0.5d, offsetZ - 0.5d, state, pos, texture));
                    }
                }
            }
        });
    }

//#if MC >= 26.3
    //$$ static SingleQuadParticle.Layer layerFor(ResourceLocation texture) {
        //$$ return LAYERS.computeIfAbsent(texture, id -> new SingleQuadParticle.Layer(true, id, RenderPipelines.TRANSLUCENT_PARTICLE, RenderPipelines.OIT_PARTICLE));
    //$$ }
//#elseif MC >= 1.21.1
    //$$ static ParticleRenderType renderTypeFor(ResourceLocation texture) {
        //$$ return RENDER_TYPES.computeIfAbsent(texture, id -> new ParticleRenderType() {
            //$$ @Override
            //$$ public BufferBuilder begin(Tesselator tesselator, TextureManager textureManager) {
                //$$ setUpParticleState(id);
                //$$ return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
            //$$ }
//$$
            //$$ @Override
            //$$ public String toString() {
                //$$ return "CHAOS_BREAK[" + id + "]";
            //$$ }
        //$$ });
    //$$ }
//#else
    static ParticleRenderType renderTypeFor(ResourceLocation texture) {
        return RENDER_TYPES.computeIfAbsent(texture, id -> new ParticleRenderType() {
            @Override
            public void begin(BufferBuilder builder, TextureManager textureManager) {
                setUpParticleState(id);
                builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
            }

            @Override
            public void end(Tesselator tesselator) {
                tesselator.end();
            }

            @Override
            public String toString() {
                return "CHAOS_BREAK[" + id + "]";
            }
        });
    }
//#endif

//#if MC < 26.3
    private static void setUpParticleState(ResourceLocation texture) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.setShader(GameRenderer::getParticleShader);
        RenderSystem.setShaderTexture(0, texture);
    }
//#endif
}
