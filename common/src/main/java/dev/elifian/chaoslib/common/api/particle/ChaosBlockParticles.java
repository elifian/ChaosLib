package dev.elifian.chaoslib.common.api.particle;

import com.mojang.blaze3d.platform.NativeImage;
import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.client.particle.ChaosBreakParticle;
import dev.elifian.chaoslib.common.client.particle.ChaosBreakParticles;
import dev.elifian.chaoslib.common.client.texture.ChaosBreakTextureFactory;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.util.IdentifierUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Creates block particles that sample a texture of the block's own choosing instead of the block atlas. */
@ClientOnly
@ChaosApi.Since("2.2.0")
public final class ChaosBlockParticles {
    private static final Map<ResourceLocation, @Nullable ResourceLocation> BREAK_TEXTURES = new HashMap<>();

    private ChaosBlockParticles() {
    }

    /**
     * 16x16 break-particle texture packed from the opaque pixels of the block texture, so particles never sample the
     * gaps of a model UV sheet. Built once per source; null if the source is missing or fully transparent.
     */
    public static @Nullable ResourceLocation breakTexture(ResourceLocation source) {
        if (BREAK_TEXTURES.containsKey(source)) {
            return BREAK_TEXTURES.get(source);
        }
        ResourceLocation generated = generateBreakTexture(source);
        BREAK_TEXTURES.put(source, generated);
        return generated;
    }

    private static @Nullable ResourceLocation generateBreakTexture(ResourceLocation source) {
        Minecraft minecraft = Minecraft.getInstance();
        Optional<Resource> resource = minecraft.getResourceManager().getResource(source);
        if (resource.isEmpty()) {
            return null;
        }
        NativeImage generated;
        try (InputStream input = resource.get().open(); NativeImage image = NativeImage.read(input)) {
            generated = ChaosBreakTextureFactory.generate(image);
        } catch (IOException exception) {
            ChaosLib.LOGGER.warn("Failed to read break particle source texture {}", source, exception);
            return null;
        }
        if (generated == null) {
            return null;
        }
        ResourceLocation id = IdentifierUtil.id(source.getNamespace(), "break_particle/" + source.getPath());
        minecraft.getTextureManager().register(id, new DynamicTexture(generated));
        return id;
    }

    /** Particle texture of the block, null to keep vanilla particles. */
    public static @Nullable ResourceLocation textureFor(BlockState state, BlockGetter level, @Nullable BlockPos pos) {
        if (pos == null || !(state.getBlock() instanceof ChaosBreakParticleProvider provider)) {
            return null;
        }
        return provider.getBreakParticleTexture(state, level, pos);
    }

    /** Vanilla terrain particle drawn with the given texture. */
    public static Particle create(ClientLevel level, double x, double y, double z,
                                  double xSpeed, double ySpeed, double zSpeed,
                                  BlockState state, BlockPos pos, ResourceLocation texture) {
        return new ChaosBreakParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, state, pos, texture);
    }

    /** Break burst spread over the block shape like vanilla. */
    public static void spawnDestroyEffects(ClientLevel level, BlockPos pos, BlockState state,
            ResourceLocation texture) {
        ChaosBreakParticles.spawnDestroyEffects(level, pos, state, texture);
    }
}
