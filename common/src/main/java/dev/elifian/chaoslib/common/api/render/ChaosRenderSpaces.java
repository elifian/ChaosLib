package dev.elifian.chaoslib.common.api.render;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.engine.ChaosEngineSpaces;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.api.light.ChaosLightEmitter;
import dev.elifian.chaoslib.common.api.light.ChaosLightRegistry;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedWorldIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Vector3d;

/**
 * Moving render spaces. Sections drawn by vanilla section buffers under a different model-view matrix are detected
 * on their own once they are drawn; providers cover sections that hold no vanilla geometry and supply exact poses.
 * Sable sub-levels have a built-in provider.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosRenderSpaces {
    private static final int WHITE = 0xFFFFFF;

    private ChaosRenderSpaces() {
    }

    /** Adds a provider; providers registered earlier win, the detected section transforms are asked last. */
    public static void register(ChaosRenderSpaceProvider provider) {
        ChaosEngineSpaces.register(provider);
    }

    /** Transform from stored to world coordinates of the block's section, or null when it renders in place. */
    public static @Nullable Matrix4d storageToWorld(Level level, int blockX, int blockY, int blockZ,
            float partialTick) {
        return ChaosEngineSpaces.storageToWorld(level, SectionPos.blockToSectionCoord(blockX),
                SectionPos.blockToSectionCoord(blockY), SectionPos.blockToSectionCoord(blockZ), partialTick);
    }

    /**
     * Calls sink for every light-emitting block of a moving space with its world position this frame, so renderers
     * can light the surroundings with it; vanilla light stays in the storage area. Client render thread only.
     */
    public static void forEachMovedLight(Level level, float partialTick, MovedLightSink sink) {
        ChaosRetainedWorldIndex index = ChaosEngine.getRetainedIndex();
        if (index == null) {
            return;
        }
        Matrix4d transform = new Matrix4d();
        Vector3d world = new Vector3d();
        index.forEachMovedLightSection((section, positions) -> {
            int sectionX = SectionPos.x(section);
            int sectionY = SectionPos.y(section);
            int sectionZ = SectionPos.z(section);
            int sectionIndex = level.getSectionIndexFromSectionY(sectionY);
            if (sectionIndex < 0 || sectionIndex >= level.getSectionsCount()
                    || !ChaosEngineSpaces.storageToWorld(level, sectionX, sectionY, sectionZ, partialTick, transform)) {
                return;
            }
            LevelChunkSection blocks = level.getChunk(sectionX, sectionZ).getSection(sectionIndex);
            for (long position : positions) {
                int x = BlockPos.getX(position);
                int y = BlockPos.getY(position);
                int z = BlockPos.getZ(position);
                BlockState state = blocks.getBlockState(x & 15, y & 15, z & 15);
                int lightLevel = state.getLightEmission();
                if (lightLevel <= 0) {
                    continue;
                }
                int color = ChaosLightRegistry.emittedColor(state);
                if (color == ChaosLightEmitter.NONE && state.getBlock() instanceof ChaosRetainedBlock retained
                        && retained.getLightColor(state) != ChaosRetainedBlock.NO_LIGHT_COLOR) {
                    color = retained.getLightColor(state);
                }
                transform.transformPosition(world.set(x + 0.5, y + 0.5, z + 0.5));
                sink.accept(position, state, world.x, world.y, world.z, lightLevel,
                        color == ChaosLightEmitter.NONE ? WHITE : color);
            }
        });
    }

    /** Where a stored position is seen in the world; the position itself when its section renders in place. */
    public static Vec3 toWorld(Level level, Vec3 stored, float partialTick) {
        Matrix4d transform = storageToWorld(level, (int) Math.floor(stored.x), (int) Math.floor(stored.y),
                (int) Math.floor(stored.z), partialTick);
        if (transform == null) {
            return stored;
        }
        Vector3d world = transform.transformPosition(new Vector3d(stored.x, stored.y, stored.z));
        return new Vec3(world.x, world.y, world.z);
    }

    /** Receives a moved light; storedPos is the emitting block's packed BlockPos in the storage area. */
    @FunctionalInterface
    public interface MovedLightSink {
        void accept(long storedPos, BlockState state, double x, double y, double z, int lightLevel, int rgb);
    }
}
