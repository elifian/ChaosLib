package dev.elifian.chaoslib.client.particle;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Spawns block break particles that sample a standalone texture. */
@ClientOnly
public final class ChaosBreakParticles {
    private static final Map<ResourceLocation, ParticleRenderType> RENDER_TYPES = new ConcurrentHashMap<>();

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
                        Minecraft.getInstance().particleEngine.add(new ChaosBreakParticle(
                                level,
                                pos.getX() + localX,
                                pos.getY() + localY,
                                pos.getZ() + localZ,
                                offsetX - 0.5d,
                                offsetY - 0.5d,
                                offsetZ - 0.5d,
                                state,
                                pos,
                                texture
                        ));
                    }
                }
            }
        });
    }

    /**
     * One render type per texture, cached because the particle engine buckets particles by their
     * render type and compares them by identity.
     */
    static ParticleRenderType renderTypeFor(ResourceLocation texture) {
        return RENDER_TYPES.computeIfAbsent(texture, id -> new ParticleRenderType() {
            @Override
//#if MC >= 1.21.1
            public BufferBuilder begin(Tesselator tesselator, TextureManager textureManager) {
//#else
            //$$ public void begin(BufferBuilder builder, TextureManager textureManager) {
//#endif
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.depthMask(true);
                RenderSystem.setShader(GameRenderer::getParticleShader);
                RenderSystem.setShaderTexture(0, id);
//#if MC >= 1.21.1
                return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
//#else
                //$$ builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
            //$$ }
//$$
            //$$ @Override
            //$$ public void end(Tesselator tesselator) {
                //$$ tesselator.end();
//#endif
            }

            @Override
            public String toString() {
                return "CHAOS_BREAK[" + id + "]";
            }
        });
    }
}
