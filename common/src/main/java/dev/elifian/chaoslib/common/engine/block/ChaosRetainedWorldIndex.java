package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.engine.ChaosEngineSpaces;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.light.ChaosLightRegistry;
import dev.elifian.chaoslib.common.api.light.ChaosLightFilter;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.common.engine.ChaosEnginePhase;
import dev.elifian.chaoslib.common.loading.GeoModelLoader;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.Long2FloatMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import dev.elifian.chaoslib.common.api.event.ChaosRetainedEvents;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import java.util.function.BiConsumer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Arrays;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import java.util.function.LongPredicate;

@ClientOnly
public final class ChaosRetainedWorldIndex {
    private static final int SECTION_SIZE = 16;
    private static final long DIRTY_SCAN_NANOS = 2_000_000L;
    private static final Direction[] FACE_DIRECTIONS = {
            Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN, Direction.SOUTH, Direction.NORTH
    };

    private final ChaosRetainedRenderBackend backend;
    private final Long2ObjectOpenHashMap<SectionEntry> sections = new Long2ObjectOpenHashMap<>();
    private long revision;
    private final LongLinkedOpenHashSet dirtySections = new LongLinkedOpenHashSet();
    private final LongLinkedOpenHashSet urgentSections = new LongLinkedOpenHashSet();
    private final Map<DrawSlotKey, Integer> drawSlotsByAppearance = new HashMap<>();
    private @Nullable ClientLevel level;
    private boolean fullRescanPending;
    private final Long2ObjectOpenHashMap<long[]> lightSourcesBySection = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<long[]> movedLightsBySection = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<long[]> movedBlockersBySection = new Long2ObjectOpenHashMap<>();
    private int lightRegistryGeneration = ChaosLightRegistry.generation();

    private final Long2ObjectOpenHashMap<PredictedAnimation> predictedAnimations = new Long2ObjectOpenHashMap<>();

    public ChaosRetainedWorldIndex(ChaosRetainedRenderBackend backend) {
        this.backend = backend;
    }

    public void setLevel(@Nullable ClientLevel newLevel) {
        if (this.level == newLevel) {
            return;
        }

        this.level = newLevel;
        clear();
    }

    public void markSectionDirty(int sectionX, int sectionY, int sectionZ) {
        this.dirtySections.add(SectionPos.asLong(sectionX, sectionY, sectionZ));
    }

    public void markSectionChanged(int sectionX, int sectionY, int sectionZ) {
        long key = SectionPos.asLong(sectionX, sectionY, sectionZ);
        this.dirtySections.remove(key);
        this.urgentSections.add(key);
    }
    public void markBlockChanged(int blockX, int blockY, int blockZ) {
        int sectionX = SectionPos.blockToSectionCoord(blockX);
        int sectionY = SectionPos.blockToSectionCoord(blockY);
        int sectionZ = SectionPos.blockToSectionCoord(blockZ);
        retriggerChangedBlock(blockX, blockY, blockZ, sectionX, sectionY, sectionZ);
        markSectionChanged(sectionX, sectionY, sectionZ);
        if ((blockX & 15) == 0) markSectionChanged(sectionX - 1, sectionY, sectionZ);
        if ((blockX & 15) == 15) markSectionChanged(sectionX + 1, sectionY, sectionZ);
        if ((blockY & 15) == 0) markSectionChanged(sectionX, sectionY - 1, sectionZ);
        if ((blockY & 15) == 15) markSectionChanged(sectionX, sectionY + 1, sectionZ);
        if ((blockZ & 15) == 0) markSectionChanged(sectionX, sectionY, sectionZ - 1);
        if ((blockZ & 15) == 15) markSectionChanged(sectionX, sectionY, sectionZ + 1);
    }

    public void forEachTracked(BiConsumer<BlockPos, BlockState> consumer) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (Long2ObjectMap.Entry<SectionEntry> entry : this.sections.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            int baseX = SectionPos.x(key) << 4;
            int baseY = SectionPos.y(key) << 4;
            int baseZ = SectionPos.z(key) << 4;
            SectionEntry section = entry.getValue();
            int[] slots = section.instanceSlotsByLocal();
            BlockState[] states = section.statesByLocal();
            for (int localIndex = 0; localIndex < slots.length; localIndex++) {
                if (slots[localIndex] < 0) {
                    continue;
                }
                BlockState state = states[localIndex];
                if (state == null) {
                    continue;
                }
                cursor.set(baseX | (localIndex & 15), baseY | ((localIndex >> 8) & 15),
                        baseZ | ((localIndex >> 4) & 15));
                consumer.accept(cursor, state);
            }
        }
    }

    public void forEachLightSource(LongConsumer consumer) {
        for (long[] positions : this.lightSourcesBySection.values()) {
            for (long position : positions) {
                consumer.accept(position);
            }
        }
    }

    private void retriggerChangedBlock(
            int blockX, int blockY, int blockZ, int sectionX, int sectionY, int sectionZ
    ) {
        ClientLevel currentLevel = this.level;
        if (currentLevel == null) {
            return;
        }
        BlockPos pos = new BlockPos(blockX, blockY, blockZ);
        BlockState state = currentLevel.getBlockState(pos);
        if (!(state.getBlock() instanceof ChaosRetainedBlock retainedBlock)) {
            return;
        }
        ChaosRetainedAppearance appearance =
                ChaosRetainedAppearanceRegistry.resolve(retainedBlock, state.getBlock(), state);
        if (appearance == null || !appearance.triggered()) {
            return;
        }
        float cycle = Math.max(0.0f, Math.min(1.0f, retainedBlock.getAnimationCycle(state)));
        triggerWithPartners(retainedBlock, state, blockX, blockY, blockZ, sectionX, sectionY, sectionZ, cycle);
    }

    public void triggerBlockAnimation(int blockX, int blockY, int blockZ, float cycle) {
        ClientLevel currentLevel = this.level;
        if (currentLevel == null) {
            return;
        }
        BlockPos pos = new BlockPos(blockX, blockY, blockZ);
        BlockState state = currentLevel.getBlockState(pos);
        if (!(state.getBlock() instanceof ChaosRetainedBlock retainedBlock)) {
            return;
        }
        ChaosRetainedAppearance appearance =
                ChaosRetainedAppearanceRegistry.resolve(retainedBlock, state.getBlock(), state);
        if (appearance == null || !appearance.triggered()) {
            return;
        }
        int sectionX = SectionPos.blockToSectionCoord(blockX);
        int sectionY = SectionPos.blockToSectionCoord(blockY);
        int sectionZ = SectionPos.blockToSectionCoord(blockZ);
        triggerWithPartners(
                retainedBlock, state, blockX, blockY, blockZ, sectionX, sectionY, sectionZ,
                Math.max(0.0f, Math.min(1.0f, cycle)));
    }

    public void predictAnimation(int blockX, int blockY, int blockZ, float activeCycle, float idleCycle,
            BooleanSupplier isActive) {
        boolean activeNow = isActive.getAsBoolean();
        this.predictedAnimations.put(
                BlockPos.asLong(blockX, blockY, blockZ), new PredictedAnimation(activeCycle, idleCycle, isActive,
                        activeNow));
        triggerBlockAnimation(blockX, blockY, blockZ, activeNow ? activeCycle : idleCycle);
    }

    private void pollPredictedAnimations() {
        if (this.predictedAnimations.isEmpty()) {
            return;
        }
        ClientLevel currentLevel = this.level;
        if (currentLevel == null) {
            this.predictedAnimations.clear();
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        ObjectIterator<Long2ObjectMap.Entry<PredictedAnimation>> iterator =
                this.predictedAnimations.long2ObjectEntrySet().iterator();
        while (iterator.hasNext()) {
            Long2ObjectMap.Entry<PredictedAnimation> entry = iterator.next();
            pos.set(entry.getLongKey());
            if (!currentLevel.isLoaded(pos) || !(currentLevel.getBlockState(pos)
                    .getBlock() instanceof ChaosRetainedBlock)) {
                iterator.remove();
                continue;
            }
            PredictedAnimation watch = entry.getValue();
            boolean activeNow = watch.isActive.getAsBoolean();
            if (activeNow != watch.lastActive) {
                watch.lastActive = activeNow;
                triggerBlockAnimation(pos.getX(), pos.getY(), pos.getZ(),
                        activeNow ? watch.activeCycle : watch.idleCycle);
            }
        }
    }

    private final PendingFinishes pendingFinishes = new PendingFinishes();

    private void pollFinishedAnimations() {
        if (this.pendingFinishes.isEmpty()) {
            return;
        }
        ClientLevel currentLevel = this.level;
        if (currentLevel == null) {
            this.pendingFinishes.clear();
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        this.pendingFinishes.poll(
                key -> {
                    pos.set(key);
                    return currentLevel.isLoaded(pos)
                            && currentLevel.getBlockState(pos).getBlock() instanceof ChaosRetainedBlock;
                },
                key -> animationCycle(pos.set(key)),
                (key, cycle) -> {
                    BlockPos finished = BlockPos.of(key);
                    ChaosRetainedEvents.fireAnimationFinished(currentLevel, finished,
                            currentLevel.getBlockState(finished), cycle);
                });
    }

    static final class PendingFinishes {
        @FunctionalInterface
        interface CycleProbe {
            float cycle(long pos);
        }

        @FunctionalInterface
        interface FinishSink {
            void finished(long pos, float cycle);
        }

        private final Long2FloatOpenHashMap pending = new Long2FloatOpenHashMap();

        boolean isEmpty() {
            return this.pending.isEmpty();
        }

        void clear() {
            this.pending.clear();
        }

        void put(long pos, float cycle) {
            this.pending.put(pos, cycle);
        }

        void poll(LongPredicate retained, CycleProbe currentCycle, FinishSink sink) {
            LongArrayList finishedPositions = null;
            FloatArrayList finishedCycles = null;
            ObjectIterator<Long2FloatMap.Entry> iterator = this.pending.long2FloatEntrySet().iterator();
            while (iterator.hasNext()) {
                Long2FloatMap.Entry entry = iterator.next();
                long key = entry.getLongKey();
                if (!retained.test(key)) {
                    iterator.remove();
                    continue;
                }
                float cycle = entry.getFloatValue();
                if (Math.abs(currentCycle.cycle(key) - cycle) < 1.0e-3f) {
                    iterator.remove();
                    if (finishedPositions == null) {
                        finishedPositions = new LongArrayList();
                        finishedCycles = new FloatArrayList();
                    }
                    finishedPositions.add(key);
                    finishedCycles.add(cycle);
                }
            }
            if (finishedPositions == null) {
                return;
            }
            for (int i = 0; i < finishedPositions.size(); i++) {
                sink.finished(finishedPositions.getLong(i), finishedCycles.getFloat(i));
            }
        }
    }

    private static final class PredictedAnimation {
        final float activeCycle;
        final float idleCycle;
        final BooleanSupplier isActive;
        boolean lastActive;

        PredictedAnimation(float activeCycle, float idleCycle, BooleanSupplier isActive, boolean lastActive) {
            this.activeCycle = activeCycle;
            this.idleCycle = idleCycle;
            this.isActive = isActive;
            this.lastActive = lastActive;
        }
    }

    private void triggerWithPartners(
            ChaosRetainedBlock retainedBlock, BlockState state,
            int blockX, int blockY, int blockZ, int sectionX, int sectionY, int sectionZ, float cycle
    ) {
        applyTrigger(SectionPos.asLong(sectionX, sectionY, sectionZ), blockX, blockY, blockZ, cycle);
        this.pendingFinishes.put(BlockPos.asLong(blockX, blockY, blockZ), cycle);
        for (BlockPos partnerOffset : retainedBlock.getMultiblockPartnerOffsets(state)) {
            int partnerX = blockX + partnerOffset.getX();
            int partnerY = blockY + partnerOffset.getY();
            int partnerZ = blockZ + partnerOffset.getZ();
            long partnerSection = SectionPos.asLong(
                    SectionPos.blockToSectionCoord(partnerX),
                    SectionPos.blockToSectionCoord(partnerY),
                    SectionPos.blockToSectionCoord(partnerZ)
            );
            applyTrigger(partnerSection, partnerX, partnerY, partnerZ, cycle);
        }
    }

    private void applyTrigger(long sectionKey, int blockX, int blockY, int blockZ, float cycle) {
        SectionEntry entry = this.sections.get(sectionKey);
        if (entry == null) {
            return;
        }
        int localIndex = ((blockY & 15) << 8) | ((blockZ & 15) << 4) | (blockX & 15);
        int instanceSlot = entry.instanceSlotsByLocal[localIndex];
        if (instanceSlot < 0 || Float.compare(entry.animationCyclesByLocal[localIndex], cycle) == 0) {
            return;
        }
        this.backend.retrigger(instanceSlot, cycle);
        entry.animationCyclesByLocal[localIndex] = cycle;
        entry.preserveByLocal[localIndex] = true;
    }

    public float animationCycle(BlockPos pos) {
        long sectionKey = SectionPos.asLong(
                SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getY()),
                SectionPos.blockToSectionCoord(pos.getZ()));
        SectionEntry entry = this.sections.get(sectionKey);
        if (entry == null) {
            return 0.0f;
        }
        int localIndex = ((pos.getY() & 15) << 8) | ((pos.getZ() & 15) << 4) | (pos.getX() & 15);
        int instanceSlot = entry.instanceSlotsByLocal[localIndex];
        return instanceSlot < 0 ? 0.0f : this.backend.animationCycle(instanceSlot);
    }

    public void markChunkDirty(int chunkX, int chunkZ) {
        ClientLevel currentLevel = this.level;
        if (currentLevel == null) {
            return;
        }

        int minSectionY = currentLevel.getMinSection();
        int maxSectionY = currentLevel.getMaxSection();
        LocalPlayer player = Minecraft.getInstance().player;
        int centreSectionY = player == null
                ? (minSectionY + maxSectionY - 1) / 2
                : SectionPos.blockToSectionCoord(player.getBlockY());
        centreSectionY = Math.max(minSectionY, Math.min(maxSectionY - 1, centreSectionY));

        int verticalRadius = Math.max(centreSectionY - minSectionY, maxSectionY - 1 - centreSectionY);
        for (int distance = 0; distance <= verticalRadius; distance++) {
            int below = centreSectionY - distance;
            if (below >= minSectionY) {
                this.dirtySections.add(SectionPos.asLong(chunkX, below, chunkZ));
            }
            int above = centreSectionY + distance;
            if (distance != 0 && above < maxSectionY) {
                this.dirtySections.add(SectionPos.asLong(chunkX, above, chunkZ));
            }
        }
    }

    public void clear() {
        this.dirtySections.clear();
        this.urgentSections.clear();
        for (Long2ObjectMap.Entry<SectionEntry> entry : this.sections.long2ObjectEntrySet()) {
            releaseSection(entry.getValue());
            this.dirtySections.add(entry.getLongKey());
        }

        this.sections.clear();
        this.lightSourcesBySection.clear();
        this.movedLightsBySection.clear();
        this.movedBlockersBySection.clear();
        this.drawSlotsByAppearance.clear();
        this.backend.clear();
        this.fullRescanPending = true;
    }

    public void processDirtySections(int budget) {
        pollPredictedAnimations();
        pollFinishedAnimations();
        if (this.level == null) {
            return;
        }

        int generation = ChaosLightRegistry.generation();
        if (generation != this.lightRegistryGeneration) {
            this.lightRegistryGeneration = generation;
            this.fullRescanPending = true;
        }
        if (this.fullRescanPending) {
            this.fullRescanPending = false;
            enqueueLoadedChunks();
        }

        while (!this.urgentSections.isEmpty()) {
            rescanSection(this.urgentSections.removeFirstLong());
        }

        long deadline = System.nanoTime() + DIRTY_SCAN_NANOS;
        int rebuilt = 0;
        while (rebuilt < budget && !this.dirtySections.isEmpty() && System.nanoTime() < deadline) {
            if (rescanSection(this.dirtySections.removeFirstLong())) {
                rebuilt++;
            }
        }
    }

    private void enqueueLoadedChunks() {
        ClientLevel currentLevel = this.level;
        if (currentLevel == null) {
            return;
        }

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            this.fullRescanPending = true;
            return;
        }

        ClientChunkCache chunkSource = currentLevel.getChunkSource();
        int radius = Minecraft.getInstance().options.getEffectiveRenderDistance() + 1;
        int centreX = player.chunkPosition().x;
        int centreZ = player.chunkPosition().z;

        for (int distance = 0; distance <= radius; distance++) {
            for (int offsetZ = -distance; offsetZ <= distance; offsetZ++) {
                for (int offsetX = -distance; offsetX <= distance; offsetX++) {
                    if (Math.max(Math.abs(offsetX), Math.abs(offsetZ)) != distance) {
                        continue;
                    }
                    int chunkX = centreX + offsetX;
                    int chunkZ = centreZ + offsetZ;
                    if (chunkSource.hasChunk(chunkX, chunkZ)) {
                        markChunkDirty(chunkX, chunkZ);
                    }
                }
            }
        }
    }

    public void forEachMovedLightSection(MovedSectionConsumer consumer) {
        forEachSection(this.movedLightsBySection, consumer);
    }

    public void forEachMovedBlockerSection(MovedSectionConsumer consumer) {
        forEachSection(this.movedBlockersBySection, consumer);
    }

    private static void forEachSection(Long2ObjectOpenHashMap<long[]> sections, MovedSectionConsumer consumer) {
        for (ObjectIterator<Long2ObjectMap.Entry<long[]>> iterator =
                sections.long2ObjectEntrySet().fastIterator(); iterator.hasNext(); ) {
            Long2ObjectMap.Entry<long[]> entry = iterator.next();
            consumer.accept(entry.getLongKey(), entry.getValue());
        }
    }

    @FunctionalInterface
    public interface MovedSectionConsumer {
        void accept(long section, long[] positions);
    }

    private void updateSectionLights(long key, @Nullable LevelChunkSection section) {
        updateLightSources(key, section);
        updateMovedSection(key, section);
    }

    private void updateMovedSection(long key, @Nullable LevelChunkSection section) {
        ClientLevel currentLevel = this.level;
        if (section == null || section.hasOnlyAir() || currentLevel == null
                || ChaosEngineSpaces.storageToWorld(currentLevel, SectionPos.x(key), SectionPos.y(key),
                        SectionPos.z(key), 1.0f) == null) {
            this.movedLightsBySection.remove(key);
            this.movedBlockersBySection.remove(key);
            return;
        }
        int baseX = SectionPos.x(key) << 4;
        int baseY = SectionPos.y(key) << 4;
        int baseZ = SectionPos.z(key) << 4;
        LongArrayList lights = new LongArrayList();
        LongArrayList blockers = new LongArrayList();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int localY = 0; localY < SECTION_SIZE; localY++) {
            for (int localZ = 0; localZ < SECTION_SIZE; localZ++) {
                for (int localX = 0; localX < SECTION_SIZE; localX++) {
                    BlockState state = section.getBlockState(localX, localY, localZ);
                    if (state.isAir()) {
                        continue;
                    }
                    cursor.set(baseX | localX, baseY | localY, baseZ | localZ);
                    if (state.getLightEmission() > 0) {
                        lights.add(cursor.asLong());
                    }
                    if (state.getLightBlock(currentLevel, cursor) > 0
                            || ChaosLightRegistry.filterColor(currentLevel, cursor, state) != ChaosLightFilter.NONE) {
                        blockers.add(cursor.asLong());
                    }
                }
            }
        }
        putOrRemove(this.movedLightsBySection, key, lights);
        putOrRemove(this.movedBlockersBySection, key, blockers);
    }

    private static void putOrRemove(Long2ObjectOpenHashMap<long[]> sections, long key, LongArrayList positions) {
        if (positions.isEmpty()) {
            sections.remove(key);
        } else {
            sections.put(key, positions.toLongArray());
        }
    }

    private void updateLightSources(long key, @Nullable LevelChunkSection section) {
        if (section == null || section.hasOnlyAir() || !section.maybeHas(ChaosLightRegistry::isEmitterBlock)) {
            if (this.lightSourcesBySection.remove(key) != null) {
                this.revision++;
            }
            return;
        }
        int baseX = SectionPos.x(key) << 4;
        int baseY = SectionPos.y(key) << 4;
        int baseZ = SectionPos.z(key) << 4;
        LongArrayList positions = new LongArrayList();
        for (int localY = 0; localY < SECTION_SIZE; localY++) {
            for (int localZ = 0; localZ < SECTION_SIZE; localZ++) {
                for (int localX = 0; localX < SECTION_SIZE; localX++) {
                    BlockState state = section.getBlockState(localX, localY, localZ);
                    if (ChaosLightRegistry.isEmitterBlock(state) && ChaosColoredLightVolume.sourceLight(state) != 0) {
                        positions.add(BlockPos.asLong(baseX | localX, baseY | localY, baseZ | localZ));
                    }
                }
            }
        }
        long[] next = positions.toLongArray();
        long[] previous = next.length == 0
                ? this.lightSourcesBySection.remove(key)
                : this.lightSourcesBySection.put(key, next);
        if (!Arrays.equals(previous == null ? new long[0] : previous, next)) {
            this.revision++;
        }
    }

    private boolean rescanSection(long key) {
        ClientLevel currentLevel = this.level;
        if (currentLevel == null) {
            return false;
        }

        SectionEntry previous = this.sections.remove(key);

        int sectionX = SectionPos.x(key);
        int sectionY = SectionPos.y(key);
        int sectionZ = SectionPos.z(key);

        LevelChunk chunk = currentLevel.getChunk(sectionX, sectionZ);
        if (chunk.isEmpty()) {
            updateSectionLights(key, null);
            if (previous != null) releaseSection(previous);
            return false;
        }
        int sectionIndex = chunk.getSectionIndexFromSectionY(sectionY);
        LevelChunkSection[] chunkSections = chunk.getSections();
        if (sectionIndex < 0 || sectionIndex >= chunkSections.length) {
            updateSectionLights(key, null);
            if (previous != null) releaseSection(previous);
            return false;
        }

        LevelChunkSection section = chunkSections[sectionIndex];
        updateSectionLights(key, section);
        if (section == null || section.hasOnlyAir()) {
            if (previous != null) releaseSection(previous);
            return false;
        }
        if (!section.maybeHas(state -> state.getBlock() instanceof ChaosRetainedBlock)) {
            if (previous != null) releaseSection(previous);
            return false;
        }

        IntArrayList instanceSlots = new IntArrayList();
        IntArrayList drawSlots = new IntArrayList();
        int[] instanceSlotsByLocal = new int[SECTION_SIZE * SECTION_SIZE * SECTION_SIZE];
        int[] drawSlotsByLocal = new int[SECTION_SIZE * SECTION_SIZE * SECTION_SIZE];
        float[] animationCyclesByLocal = new float[SECTION_SIZE * SECTION_SIZE * SECTION_SIZE];
        BlockState[] statesByLocal = new BlockState[SECTION_SIZE * SECTION_SIZE * SECTION_SIZE];
        boolean[] preserveByLocal = new boolean[SECTION_SIZE * SECTION_SIZE * SECTION_SIZE];
        Arrays.fill(instanceSlotsByLocal, -1);
        Arrays.fill(drawSlotsByLocal, -1);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos neighbour = new BlockPos.MutableBlockPos();
        int[] faceLight = new int[6];

        for (int localY = 0; localY < SECTION_SIZE; localY++) {
            for (int localZ = 0; localZ < SECTION_SIZE; localZ++) {
                for (int localX = 0; localX < SECTION_SIZE; localX++) {
                    int localIndex = (localY << 8) | (localZ << 4) | localX;
                    BlockState state = section.getBlockState(localX, localY, localZ);
                    if (!(state.getBlock() instanceof ChaosRetainedBlock retainedBlock)) {
                        continue;
                    }

                    ChaosRetainedAppearance appearance = ChaosRetainedAppearanceRegistry.resolve(retainedBlock,
                            state.getBlock(), state);
                    if (appearance == null) {
                        continue;
                    }

                    int worldX = (sectionX << 4) + localX;
                    int worldY = (sectionY << 4) + localY;
                    int worldZ = (sectionZ << 4) + localZ;
                    cursor.set(worldX, worldY, worldZ);

                    ChaosShaderEffect.Applied appliedEffect = retainedBlock.getShaderEffect(currentLevel, cursor,
                            state);
                    int drawSlot = resolveDrawSlot(appearance, appliedEffect == null ? null : appliedEffect.effect());
                    int packedLight = LevelRenderer.getLightColor(currentLevel, cursor);
                    int cullMask = 0;
                    for (Direction direction : FACE_DIRECTIONS) {
                        int faceBit = faceBit(direction);
                        neighbour.setWithOffset(cursor, direction);
                        faceLight[faceBit] = compactLight(LevelRenderer.getLightColor(currentLevel, neighbour));
                        if (appearance.occludesNeighbors() && neighbourOccludes(currentLevel, neighbour)) {
                            cullMask |= 1 << faceBit;
                        }
                    }
                    float phase = appearance.phaseByPosition()
                            ? ChaosEnginePhase.forPosition(worldX, worldY, worldZ)
                            : 0.0f;
                    float animationCycle = Math.max(0.0f,
                            Math.min(1.0f, retainedBlock.getAnimationCycle(currentLevel, cursor, state)));
                    int instanceSlot = -1;
                    float recordedCycle = animationCycle;
                    if (previous != null && appearance.triggered()) {
                        int previousSlot = previous.instanceSlotsByLocal[localIndex];
                        int previousDrawSlot = previous.drawSlotsByLocal[localIndex];
                        float previousCycle = previous.animationCyclesByLocal[localIndex];
                        BlockState previousState = previous.statesByLocal[localIndex];
                        boolean preserveTriggered = previous.preserveByLocal[localIndex];
                        if (previousSlot >= 0
                                && previousDrawSlot == drawSlot
                                && previousState != null
                                && (preserveTriggered
                                || (previousState != state
                                && Float.compare(previousCycle, animationCycle) != 0))) {
                            if (preserveTriggered) {
                                recordedCycle = previousCycle;
                            } else {
                                this.backend.retrigger(previousSlot, animationCycle);
                            }
                            previous.instanceSlotsByLocal[localIndex] = -1;
                            instanceSlot = previousSlot;
                        }
                    }
                    if (instanceSlot < 0) {
                        instanceSlot = this.backend.addInstance(
                                drawSlot,
                                worldX,
                                worldY,
                                worldZ,
                                retainedBlock.getOffsetX(currentLevel, cursor, state),
                                retainedBlock.getOffsetY(currentLevel, cursor, state),
                                retainedBlock.getOffsetZ(currentLevel, cursor, state),
                                retainedBlock.getScale(currentLevel, cursor, state),
                                phase,
                                appearance.animationSpeed(),
                                multiplyTint(appearance.tint(), retainedBlock.getTint(currentLevel, cursor, state)),
                                packedLight,
                                retainedBlock.getYawDegrees(currentLevel, cursor, state),
                                faceLight,
                                cullMask,
                                appearance.triggered(),
                                animationCycle,
                                appliedEffect == null ? 0.0f : appliedEffect.x(),
                                appliedEffect == null ? 0.0f : appliedEffect.y(),
                                appliedEffect == null ? 0.0f : appliedEffect.z(),
                                appliedEffect == null ? 0.0f : appliedEffect.w());
                    }
                    instanceSlots.add(instanceSlot);
                    drawSlots.add(drawSlot);
                    instanceSlotsByLocal[localIndex] = instanceSlot;
                    drawSlotsByLocal[localIndex] = drawSlot;
                    animationCyclesByLocal[localIndex] = recordedCycle;
                    statesByLocal[localIndex] = state;
                    preserveByLocal[localIndex] = appearance.triggered();
                }
            }
        }
        if (previous != null) {
            releaseSection(previous);
        }
        if (instanceSlots.isEmpty()) {
            return true;
        }

        this.revision++;
        this.sections.put(key, new SectionEntry(
                instanceSlots.toIntArray(), drawSlots.toIntArray(), instanceSlotsByLocal, drawSlotsByLocal,
                animationCyclesByLocal, statesByLocal, preserveByLocal));
        return true;
    }

    static int compactLight(int packedLight) {
        return ((packedLight >> 4) & 0xF) | (((packedLight >> 20) & 0xF) << 4);
    }

    static int faceBit(Direction direction) {
        return switch (direction) {
            case EAST -> 0;
            case WEST -> 1;
            case UP -> 2;
            case DOWN -> 3;
            case SOUTH -> 4;
            case NORTH -> 5;
        };
    }

    private static boolean neighbourOccludes(ClientLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChaosRetainedBlock retainedBlock)) {
            return false;
        }
        ChaosRetainedAppearance appearance =
                ChaosRetainedAppearanceRegistry.resolve(retainedBlock, state.getBlock(), state);
        return appearance != null && appearance.occludesNeighbors();
    }
    public long revision() {
        return this.revision;
    }

    private void releaseSection(SectionEntry entry) {
        this.revision++;
        for (int localIndex = 0; localIndex < entry.instanceSlotsByLocal.length; localIndex++) {
            int instanceSlot = entry.instanceSlotsByLocal[localIndex];
            if (instanceSlot >= 0) {
                this.backend.removeInstance(entry.drawSlotsByLocal[localIndex], instanceSlot);
            }
        }
    }

    private int resolveDrawSlot(ChaosRetainedAppearance appearance, @Nullable ChaosShaderEffect effect) {
        DrawSlotKey key = new DrawSlotKey(appearance, effect);
        Integer existing = this.drawSlotsByAppearance.get(key);
        if (existing != null) {
            return existing;
        }

        GeoAnimationData animationData = appearance.animation() == null
                ? null
                : GeoAnimationLoader.load(appearance.animation());
        int drawSlot = this.backend.registerDraw(
                GeoModelLoader.load(appearance.model()),
                animationData,
                appearance.clip(),
                appearance.texture(),
                RenderType.entityCutoutNoCull(appearance.texture()),
                effect,
                appearance.boundingRadius(), appearance.model());
        this.drawSlotsByAppearance.put(key, drawSlot);
        return drawSlot;
    }

    private static int multiplyTint(int a, int b) {
        if (b == ChaosRetainedAppearance.NO_TINT) {
            return a;
        }
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int product = ((a >>> shift) & 0xFF) * ((b >>> shift) & 0xFF) / 255;
            result |= product << shift;
        }
        return result;
    }

    private record DrawSlotKey(ChaosRetainedAppearance appearance, @Nullable ChaosShaderEffect effect) {
    }

    private record SectionEntry(
            int[] instanceSlots,
            int[] drawSlots,
            int[] instanceSlotsByLocal,
            int[] drawSlotsByLocal,
            float[] animationCyclesByLocal,
            BlockState[] statesByLocal,
            boolean[] preserveByLocal
    ) {
    }
}
