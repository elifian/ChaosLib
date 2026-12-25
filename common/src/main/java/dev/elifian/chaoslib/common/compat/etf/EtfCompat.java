package dev.elifian.chaoslib.common.compat.etf;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Entity Texture Features: the textures, glow, enchantment, render type and light it gives each block entity, for the
 * built-in visuals. ChaosLib reads ETF 7.2 on every Minecraft version it supports; any other ETF version, or a 7.2
 * release whose internals {@link EtfTextures} reads changed, leaves the types ETF retextures to their vanilla renderers.
 */
@ClientOnly
public final class EtfCompat {
    private static final String MOD_ID = "entity_texture_features";
    private static final boolean LOADED = Services.PLATFORM.isModLoaded(MOD_ID);
    private static final boolean SUPPORTED = LOADED && EtfRules.supports(Services.PLATFORM.modVersion(MOD_ID));
    // Set on the render thread when ETF's internals fail to link, read by accepts on any thread.
    private static volatile boolean broken;

    private EtfCompat() {
    }

    /** Whether ETF is loaded in a version ChaosLib cannot ask, so the types it retextures stay vanilla. */
    public static boolean unsupported() {
        return LOADED && (!SUPPORTED || broken);
    }

    public static ChaosVanillaTextures textures() {
        return SUPPORTED && !broken ? Guarded.INSTANCE : ChaosVanillaTextures.VANILLA;
    }

    /**
     * Turns the integration off for the session after ETF's internals failed to link, as {@link #unsupported} then
     * reports, and has the renderers ChaosLib took block entities from draw them again.
     */
    private static void fail(LinkageError error) {
        if (broken) return;
        broken = true;
        ChaosLib.LOGGER.error("Entity Texture Features {} changed the internals ChaosLib reads; its block entities keep their renderers", Services.PLATFORM.modVersion(MOD_ID), error);
        ChaosEngine.handBack();
    }

    /** {@link EtfTextures}, the only class touching ETF's internals, behind the one boundary that catches a failed link. */
    private static final class Guarded implements ChaosVanillaTextures {
        static final Guarded INSTANCE = new Guarded();

        @Override
        public @Nullable Look look(BlockEntity blockEntity, ResourceLocation texture) {
            try {
                return EtfTextures.INSTANCE.look(blockEntity, texture);
            } catch (LinkageError error) {
                fail(error);
                return null;
            }
        }

        @Override
        public int light(BlockEntity blockEntity, int packedLight) {
            try {
                return EtfTextures.INSTANCE.light(blockEntity, packedLight);
            } catch (LinkageError error) {
                fail(error);
                return packedLight;
            }
        }

        @Override
        public boolean changes(ResourceLocation texture) {
            try {
                return EtfTextures.INSTANCE.changes(texture);
            } catch (LinkageError error) {
                fail(error);
                return false;
            }
        }

        @Override
        public boolean due(BlockEntity blockEntity) {
            try {
                return EtfTextures.INSTANCE.due(blockEntity);
            } catch (LinkageError error) {
                fail(error);
                return false;
            }
        }

        @Override
        public void clear() {
            try {
                EtfTextures.INSTANCE.clear();
            } catch (LinkageError error) {
                fail(error);
            }
        }
    }
}
