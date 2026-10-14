package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;

public final class ChaosAnimatedCollisionBlocks {
    private static final Index EMPTY = new Index(Set.of(), 0.0d);

    private static volatile Index index;

    private ChaosAnimatedCollisionBlocks() {
    }

    public static void invalidate() {
        index = null;
    }

    public static boolean isEmpty() {
        return index().states().isEmpty();
    }

    public static void forEachNear(Level level, AABB box, Visitor visitor) {
        Index current = index();
        if (current.states().isEmpty()) {
            return;
        }
        double radius = current.radius();
        int minX = (int) Math.floor(box.minX - radius);
        int minY = Math.max(level.getMinBuildHeight(), (int) Math.floor(box.minY - radius));
        int minZ = (int) Math.floor(box.minZ - radius);
        int maxX = (int) Math.floor(box.maxX + radius);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, (int) Math.floor(box.maxY + radius));
        int maxZ = (int) Math.floor(box.maxZ + radius);
        if (minY > maxY) {
            return;
        }
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int chunkX =
                SectionPos.blockToSectionCoord(minX); chunkX <= SectionPos.blockToSectionCoord(maxX); chunkX++) {
            for (int chunkZ =
                    SectionPos.blockToSectionCoord(minZ); chunkZ <= SectionPos.blockToSectionCoord(maxZ); chunkZ++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) {
                    continue;
                }
                LevelChunkSection[] sections = chunk.getSections();
                for (int sectionY = SectionPos.blockToSectionCoord(minY);
                        sectionY <= SectionPos.blockToSectionCoord(maxY); sectionY++) {
                    LevelChunkSection section = sections[chunk.getSectionIndexFromSectionY(sectionY)];
                    if (section.hasOnlyAir() || !section.maybeHas(current.states()::contains)) {
                        continue;
                    }
                    int fromX = Math.max(minX, SectionPos.sectionToBlockCoord(chunkX));
                    int toX = Math.min(maxX, SectionPos.sectionToBlockCoord(chunkX, 15));
                    int fromY = Math.max(minY, SectionPos.sectionToBlockCoord(sectionY));
                    int toY = Math.min(maxY, SectionPos.sectionToBlockCoord(sectionY, 15));
                    int fromZ = Math.max(minZ, SectionPos.sectionToBlockCoord(chunkZ));
                    int toZ = Math.min(maxZ, SectionPos.sectionToBlockCoord(chunkZ, 15));
                    for (int y = fromY; y <= toY; y++) {
                        for (int z = fromZ; z <= toZ; z++) {
                            for (int x = fromX; x <= toX; x++) {
                                BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
                                if (current.states().contains(state)) {
                                    visitor.visit(cursor.set(x, y, z).immutable(), state,
                                            (ChaosRetainedBlock) state.getBlock());
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static Index index() {
        Index current = index;
        if (current == null) {
            current = build();
            index = current;
        }
        return current;
    }

    private static Index build() {
        Set<BlockState> states = new ReferenceOpenHashSet<>();
        double radius = 0.0d;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof ChaosRetainedBlock retained)) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                ChaosRetainedAppearance appearance = retained.hasAnimatedCollision(state)
                        ? retained.getAppearance(state) : null;
                if (appearance != null) {
                    states.add(state);
                    radius = Math.max(radius, appearance.boundingRadius());
                }
            }
        }
        return states.isEmpty() ? EMPTY : new Index(states, radius);
    }

    @FunctionalInterface
    public interface Visitor {
        void visit(BlockPos pos, BlockState state, ChaosRetainedBlock block);
    }

    private record Index(Set<BlockState> states, double radius) {
    }
}
