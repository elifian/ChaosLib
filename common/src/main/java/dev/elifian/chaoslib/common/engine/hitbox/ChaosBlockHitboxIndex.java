package dev.elifian.chaoslib.common.engine.hitbox;

import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxBlock;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxProvider;
import dev.elifian.chaoslib.common.engine.binding.ChaosLazyIndex;
import dev.elifian.chaoslib.common.engine.hook.AnimatedCollisionPalette;
import dev.elifian.chaoslib.common.engine.hook.ClientLoadedChunks;
import dev.elifian.chaoslib.common.mixin.engine.server.ChunkMapAccessor;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Block states that may carry hitboxes: blocks with a provider, block tag members, blocks of block entity types with a
 * provider and of block entity classes implementing one. Immutable and rebuilt after registration, tag reload or the
 * first sighting of a new self-providing block entity type, so readers on any thread see one consistent snapshot.
 */
public final class ChaosBlockHitboxIndex {
    private static final Index EMPTY = new Index(Map.of(), Set.of(), 0.0d);

    private static final ChaosLazyIndex<Index> INDEX = new ChaosLazyIndex<>(ChaosBlockHitboxIndex::build);
    // Self-providing block entity types seen so far, with the reach of their first instance.
    private static volatile Map<BlockEntityType<?>, Double> selfTypes = Map.of();

    private ChaosBlockHitboxIndex() {
    }

    public static void invalidate() {
        INDEX.invalidate();
    }

    /** Tags were rebound; only tag rules depend on them. */
    public static void onTagsBound() {
        if (ChaosHitboxRegistry.BLOCKS.hasTags()) INDEX.invalidate();
    }

    /** Learns block entity types whose class implements {@link ChaosHitboxProvider}, as their instances load. */
    public static void noteBlockEntity(BlockEntity blockEntity) {
        if (!(blockEntity instanceof ChaosHitboxProvider<?> provider) || selfTypes.containsKey(blockEntity.getType())) return;
        synchronized (ChaosBlockHitboxIndex.class) {
            if (selfTypes.containsKey(blockEntity.getType())) return;
            Map<BlockEntityType<?>, Double> grown = new HashMap<>(selfTypes);
            grown.put(blockEntity.getType(), provider.reach());
            selfTypes = Map.copyOf(grown);
            INDEX.invalidate();
        }
    }

    public static boolean isEmpty() {
        return index().rules().isEmpty();
    }

    public static boolean covers(BlockState state) {
        Index current = index();
        return !current.rules().isEmpty() && current.rules().containsKey(state);
    }

    @Nullable
    static StateRule rule(BlockState state) {
        return index().rules().get(state);
    }

    /** Farthest a part may reach outside its cell. */
    public static double reach() {
        return index().radius();
    }

    public static void forEachNear(Level level, AABB box, Visitor visitor) {
        Index current = index();
        if (current.rules().isEmpty() || !Double.isFinite(box.minX + box.minY + box.minZ + box.maxX + box.maxY + box.maxZ)) {
            return;
        }
        double radius = current.radius();
        int minX = (int) Math.floor(box.minX - radius);
        int minY = Math.max(level.getMinBuildHeight(), (int) Math.floor(box.minY - radius));
        int minZ = (int) Math.floor(box.minZ - radius);
        int maxX = (int) Math.floor(box.maxX + radius);
//#if MC >= 26.3
        //$$ int maxY = Math.min(level.getMaxY(), (int) Math.floor(box.maxY + radius));
//#else
        int maxY = Math.min(level.getMaxBuildHeight() - 1, (int) Math.floor(box.maxY + radius));
//#endif
        int maxZ = (int) Math.floor(box.maxZ + radius);
        if (minY > maxY) return;
        Window window = new Window(current, visitor, new BlockPos.MutableBlockPos(), minX, minY, minZ, maxX, maxY, maxZ);
        int minChunkX = SectionPos.blockToSectionCoord(minX);
        int minChunkZ = SectionPos.blockToSectionCoord(minZ);
        int maxChunkX = SectionPos.blockToSectionCoord(maxX);
        int maxChunkZ = SectionPos.blockToSectionCoord(maxZ);
        long columns = ((long) maxChunkX - minChunkX + 1) * ((long) maxChunkZ - minChunkZ + 1);
        if (columns > level.getChunkSource().getLoadedChunksCount()) {
            visitLoadedChunks(level, window);
            return;
        }
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk != null) window.visit(chunk, chunkX, chunkZ);
            }
        }
    }

    private static void visitLoadedChunks(Level level, Window window) {
        if (level instanceof ServerLevel serverLevel) {
            ServerChunkCache chunkSource = serverLevel.getChunkSource();
            LongIterator keys = ((ChunkMapAccessor) chunkSource.chunkMap).chaoslib$visibleChunkMap().keySet().iterator();
            while (keys.hasNext()) {
                long key = keys.nextLong();
                int chunkX = ChunkPos.getX(key);
                int chunkZ = ChunkPos.getZ(key);
                if (!window.containsChunk(chunkX, chunkZ)) continue;
                LevelChunk chunk = chunkSource.getChunkNow(chunkX, chunkZ);
                if (chunk != null) window.visit(chunk, chunkX, chunkZ);
            }
            return;
        }
        AtomicReferenceArray<LevelChunk> chunks = ((ClientLoadedChunks) level.getChunkSource()).chaoslib$loadedChunks();
        for (int i = 0; i < chunks.length(); i++) {
            LevelChunk chunk = chunks.get(i);
            if (chunk == null) continue;
            int chunkX = SectionPos.blockToSectionCoord(chunk.getPos().getMinBlockX());
            int chunkZ = SectionPos.blockToSectionCoord(chunk.getPos().getMinBlockZ());
            if (window.containsChunk(chunkX, chunkZ)) window.visit(chunk, chunkX, chunkZ);
        }
    }

    private static Index index() {
        return INDEX.get();
    }

    private static Index build() {
        Map<BlockEntityType<?>, Double> blockEntityReach = new HashMap<>(selfTypes);
        for (Map.Entry<BlockEntityType<?>, ChaosHitboxRegistry.BlockEntityBinding<?>> entry : ChaosHitboxRegistry.BLOCK_ENTITIES.keys().entrySet()) blockEntityReach.merge(entry.getKey(), entry.getValue().provider().reach(), Math::max);
        if (ChaosHitboxRegistry.BLOCKS.isEmpty() && blockEntityReach.isEmpty()) return EMPTY;
        Map<BlockState, StateRule> rules = new Reference2ObjectOpenHashMap<>();
        double radius = 0.0d;
        for (Block block : BuiltInRegistries.BLOCK) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                ChaosHitboxProvider<?> blockProvider = ChaosHitboxRegistry.BLOCKS.of(state);
                boolean blockEntity = false;
                for (Map.Entry<BlockEntityType<?>, Double> entry : blockEntityReach.entrySet()) {
                    if (!entry.getKey().isValid(state)) continue;
                    blockEntity = true;
                    radius = Math.max(radius, entry.getValue());
                }
                if (blockProvider == null && !blockEntity) continue;
                if (blockProvider != null) radius = Math.max(radius, blockProvider.reach());
                rules.put(state, new StateRule(blockProvider, blockEntity));
            }
        }
        return rules.isEmpty() ? EMPTY : new Index(rules, rules.keySet(), radius);
    }

    @FunctionalInterface
    public interface Visitor {
        void visit(BlockPos pos, BlockState state);
    }

    /**
     * @param blockProvider provider whose owner is a {@link ChaosHitboxBlock}: the Block itself, a registered one or a tag's
     * @param blockEntity whether a block entity at the state may carry a provider, which wins over blockProvider
     */
    record StateRule(@Nullable ChaosHitboxProvider<?> blockProvider, boolean blockEntity) {
    }

    // states is the rules' key set kept as one instance: palettes cache their answer per set identity.
    private record Index(Map<BlockState, StateRule> rules, Set<BlockState> states, double radius) {
    }

    private record Window(Index index, Visitor visitor, BlockPos.MutableBlockPos cursor, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        boolean containsChunk(int chunkX, int chunkZ) {
            return chunkX >= SectionPos.blockToSectionCoord(minX) && chunkX <= SectionPos.blockToSectionCoord(maxX) && chunkZ >= SectionPos.blockToSectionCoord(minZ) && chunkZ <= SectionPos.blockToSectionCoord(maxZ);
        }

        void visit(LevelChunk chunk, int chunkX, int chunkZ) {
            LevelChunkSection[] sections = chunk.getSections();
            for (int sectionY = SectionPos.blockToSectionCoord(minY); sectionY <= SectionPos.blockToSectionCoord(maxY); sectionY++) {
                LevelChunkSection section = sections[chunk.getSectionIndexFromSectionY(sectionY)];
                if (section.hasOnlyAir() || !((AnimatedCollisionPalette) section.getStates()).chaoslib$mayHaveAnimatedCollision(index.states())) continue;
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
                            if (index.states().contains(state)) {
                                visitor.visit(cursor.set(x, y, z).immutable(), state);
                            }
                        }
                    }
                }
            }
        }
    }
}
