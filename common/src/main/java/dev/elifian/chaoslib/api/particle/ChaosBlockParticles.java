package dev.elifian.chaoslib.api.particle;

import com.mojang.blaze3d.platform.NativeImage;
import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.client.particle.ChaosBreakParticle;
import dev.elifian.chaoslib.client.particle.ChaosBreakParticles;
import dev.elifian.chaoslib.client.texture.ChaosBreakTextureFactory;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.util.IdentifierUtil;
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
public final class ChaosBlockParticles {
    /** Source texture -> generated break texture id, or {@code null} when the source has nothing to sample. */
    private static final Map<ResourceLocation, @Nullable ResourceLocation> BREAK_TEXTURES = new HashMap<>();

    private ChaosBlockParticles() {
    }

    /**
     * A break-particle texture built from {@code source}, the texture the block is drawn with (a model UV sheet
     * included): its opaque pixels packed into 16x16 by {@link ChaosBreakTextureFactory}, so particles never
     * sample the transparent gaps of a UV layout. Generated once per source and kept for the session; returns
     * {@code null} if {@code source} is missing or fully transparent. Meant for
     * {@link ChaosBreakParticleProvider#getBreakParticleTexture}.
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

    /**
     * The texture the given block wants its particles drawn from, or {@code null} if it does not
     * provide one -- in which case the caller should leave vanilla's particle alone.
     */
    public static @Nullable ResourceLocation textureFor(BlockState state, BlockGetter level, @Nullable BlockPos pos) {
        if (pos == null || !(state.getBlock() instanceof ChaosBreakParticleProvider provider)) {
            return null;
        }
        return provider.getBreakParticleTexture(state, level, pos);
    }

    /**
     * A single particle, equivalent to vanilla's terrain particle but bound to {@code texture}.
     */
    public static Particle create(ClientLevel level, double x, double y, double z,
                                  double xSpeed, double ySpeed, double zSpeed,
                                  BlockState state, BlockPos pos, ResourceLocation texture) {
        return new ChaosBreakParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, state, pos, texture);
    }

    /**
     * The full burst a block gives off when broken, spread over its shape the way vanilla does.
     */
    public static void spawnDestroyEffects(ClientLevel level, BlockPos pos, BlockState state, ResourceLocation texture) {
        ChaosBreakParticles.spawnDestroyEffects(level, pos, state, texture);
    }
}
