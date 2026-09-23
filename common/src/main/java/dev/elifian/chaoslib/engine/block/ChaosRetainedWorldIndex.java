package dev.elifian.chaoslib.engine.block;

import dev.elifian.chaoslib.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.engine.ChaosEnginePhase;
import dev.elifian.chaoslib.loading.GeoModelLoader;
import dev.elifian.chaoslib.platform.ClientOnly;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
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
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Arrays;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Client-side replacement for per-block {@code BlockEntity} storage.
 *
 * <p>Instead of one heap object, one chunk-map entry and one renderer call per animated block, a section
 * holds two parallel {@code int} arrays: the engine instance slot and the draw slot of each retained block it
 * contains. That is eight bytes per block with no ticking, no NBT and no dispatch.
 *
 * <p>Sections are rescanned only when Minecraft marks them dirty, and only a bounded number per frame, so
 * registration cost never scales with the number of rendered blocks.
 *
 * <p>Each instance samples one vanilla packed light per face, at the position one block into the direction
 * that face points (matching {@code ModelBlockRenderer}'s flat-lighting convention), instead of a single
 * flat light for the whole block. This is what keeps a lit face and its unlit neighbour from meeting at a
 * hard seam. When an appearance opts into {@link ChaosRetainedAppearance#occludesNeighbors()}, a face is also
 * skipped entirely once the touching neighbour occludes it too, matching how vanilla drops the shared face
 * between two solid blocks. Both values are recomputed on section invalidation; authoritative block changes
 * also invalidate an axis-adjacent section when the changed block lies on a section boundary.
 */
@ClientOnly
public final class ChaosRetainedWorldIndex {
    private static final int SECTION_SIZE = 16;
    private static final float BLOCK_CENTRE = 0.5f;
    private static final Direction[] FACE_DIRECTIONS = {
            Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN, Direction.SOUTH, Direction.NORTH
    };

    private final ChaosRetainedRenderBackend backend;
    private final Long2ObjectOpenHashMap<SectionEntry> sections = new Long2ObjectOpenHashMap<>();
    private final LongLinkedOpenHashSet dirtySections = new LongLinkedOpenHashSet();
    private final LongLinkedOpenHashSet urgentSections = new LongLinkedOpenHashSet();
    private final Map<ChaosRetainedAppearance, Integer> drawSlotsByAppearance = new HashMap<>();
    private @Nullable ClientLevel level;
    private boolean fullRescanPending;

    // Positions with a client-side prediction currently armed; see #predictAnimation. Independent of
    // dirtySections/sections above, which track authoritative world content, not predicted client state.
    private final Long2ObjectOpenHashMap<PredictedAnimation> predictedAnimations = new Long2ObjectOpenHashMap<>();

    public ChaosRetainedWorldIndex(ChaosRetainedRenderBackend backend) {
        this.backend = backend;
    }

    /** Binds the index to a client level, dropping all state when the level changes. */
    public void setLevel(@Nullable ClientLevel newLevel) {
        if (this.level == newLevel) {
            return;
        }

        this.level = newLevel;
        clear();
    }

    /** Queues a section for rescanning, addressed in section coordinates. */
    public void markSectionDirty(int sectionX, int sectionY, int sectionZ) {
        this.dirtySections.add(SectionPos.asLong(sectionX, sectionY, sectionZ));
    }

    /**
     * Queues a section changed by an authoritative client-world mutation. Urgent sections are rebuilt before
     * the next draw and removed from the background discovery queue, so one bulk update appears atomically.
     */
    public void markSectionChanged(int sectionX, int sectionY, int sectionZ) {
        long key = SectionPos.asLong(sectionX, sectionY, sectionZ);
        this.dirtySections.remove(key);
        this.urgentSections.add(key);
    }
    /**
     * Queues a changed block's section and every directly adjacent section whose boundary face depends on
     * that block. The set deduplicates bulk edits, while urgent processing keeps the culling result atomic.
     */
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

    /**
     * Immediately retriggers a triggered block's GPU animation (and its multiblock partners') to an explicit
     * cycle, without reading it back from block state - the caller (e.g. a {@code Level.blockEvent} handler)
     * fires before the slower, eventually consistent block-state-change packet, so that state may still be
     * stale here. Structural lookups (appearance, partner offsets) still read the live state, since those
     * never change between trigger and state-change.
     */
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

    /**
     * Registers (or replaces) a client-side prediction for this position: every frame, {@code isActive} is
     * polled, and the instant it flips, {@code activeCycle} or {@code idleCycle} is triggered - not at some
     * earlier guessed moment, so the animation and whatever {@code isActive} itself observes (a menu screen
     * opening, a toggled state being applied, ...) can never visibly drift apart. Stays registered until
     * this position predicts again; evaluating one cheap predicate per frame is negligible.
     */
    public void predictAnimation(int blockX, int blockY, int blockZ, float activeCycle, float idleCycle, BooleanSupplier isActive) {
        boolean activeNow = isActive.getAsBoolean();
        this.predictedAnimations.put(
                BlockPos.asLong(blockX, blockY, blockZ), new PredictedAnimation(activeCycle, idleCycle, isActive, activeNow));
        triggerBlockAnimation(blockX, blockY, blockZ, activeNow ? activeCycle : idleCycle);
    }

    private void pollPredictedAnimations() {
        if (this.predictedAnimations.isEmpty()) {
            return;
        }
        for (Long2ObjectMap.Entry<PredictedAnimation> entry : this.predictedAnimations.long2ObjectEntrySet()) {
            PredictedAnimation watch = entry.getValue();
            boolean activeNow = watch.isActive.getAsBoolean();
            if (activeNow != watch.lastActive) {
                watch.lastActive = activeNow;
                BlockPos pos = BlockPos.of(entry.getLongKey());
                triggerBlockAnimation(pos.getX(), pos.getY(), pos.getZ(), activeNow ? watch.activeCycle : watch.idleCycle);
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

    /**
     * Applies one already-computed animation cycle to whichever position it names, skipping recomputation
     * of that position's own state - the caller (either the changed block itself, or one of its multiblock
     * partners via {@link ChaosRetainedBlock#getMultiblockPartnerOffsets}) has already decided the target.
     * A later, separately-arriving update for that same position that resolves to the identical cycle then
     * becomes a no-op here, so this and that position's own trigger never fight each other.
     */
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
        this.backend.retrigger(instanceSlot, cycle >= 0.5f);
        entry.animationCyclesByLocal[localIndex] = cycle;
        entry.preserveByLocal[localIndex] = true;
    }


    /**
     * Queues every section of a chunk. Minecraft does not mark sections dirty when a chunk streams in or out,
     * so chunk lifecycle has to enqueue them explicitly or the blocks it carries are never registered.
     */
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

    /**
     * Requests a rescan of every loaded chunk. Used after a renderer reload, which drops all instances but
     * produces no per-section invalidation to rebuild them from.
     */
    public void requestFullRescan() {
        this.fullRescanPending = true;
    }

    /** Drops every tracked section and its engine instances. */
    public void clear() {
        this.dirtySections.clear();
        this.urgentSections.clear();
        for (Long2ObjectMap.Entry<SectionEntry> entry : this.sections.long2ObjectEntrySet()) {
            releaseSection(entry.getValue());
            // Rebuild sections already known to contain retained blocks before the broad loaded-chunk scan.
            this.dirtySections.add(entry.getLongKey());
        }

        this.sections.clear();
        this.drawSlotsByAppearance.clear();
        this.backend.clear();
        this.fullRescanPending = true;
    }

    /** Returns the number of sections currently holding retained blocks. */
    public int getTrackedSectionCount() {
        return this.sections.size();
    }

    /**
     * Rebuilds all authoritative world mutations, then consumes at most {@code budget} background discovery
     * sections. Bulk updates are deliberately unbounded here: showing half of one {@code /fill} for several
     * frames is both slower perceptually and inconsistent with the already-committed client chunk state.
     */
    public void processDirtySections(int budget) {
        pollPredictedAnimations();
        if (this.level == null) {
            return;
        }

        if (this.fullRescanPending) {
            this.fullRescanPending = false;
            enqueueLoadedChunks();
        }

        while (!this.urgentSections.isEmpty()) {
            rescanSection(this.urgentSections.removeFirstLong());
        }

        int processed = 0;
        while (processed < budget && !this.dirtySections.isEmpty()) {
            rescanSection(this.dirtySections.removeFirstLong());
            processed++;
        }
    }

    /**
     * Enqueues every chunk currently held by the client chunk cache. The per-section early-outs make this
     * cheap, and it only runs on a renderer reload rather than per frame.
     */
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

    private void rescanSection(long key) {
        ClientLevel currentLevel = this.level;
        if (currentLevel == null) {
            return;
        }

        SectionEntry previous = this.sections.remove(key);

        int sectionX = SectionPos.x(key);
        int sectionY = SectionPos.y(key);
        int sectionZ = SectionPos.z(key);

        LevelChunk chunk = currentLevel.getChunk(sectionX, sectionZ);
        if (chunk.isEmpty()) {
            if (previous != null) releaseSection(previous);
            return;
        }

        int sectionIndex = chunk.getSectionIndexFromSectionY(sectionY);
        LevelChunkSection[] chunkSections = chunk.getSections();
        if (sectionIndex < 0 || sectionIndex >= chunkSections.length) {
            if (previous != null) releaseSection(previous);
            return;
        }

        LevelChunkSection section = chunkSections[sectionIndex];
        if (section == null || section.hasOnlyAir()) {
            if (previous != null) releaseSection(previous);
            return;
        }

        if (!section.maybeHas(state -> state.getBlock() instanceof ChaosRetainedBlock)) {
            if (previous != null) releaseSection(previous);
            return;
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

                    ChaosRetainedAppearance appearance = ChaosRetainedAppearanceRegistry.resolve(retainedBlock, state.getBlock(), state);
                    if (appearance == null) {
                        continue;
                    }

                    int worldX = (sectionX << 4) + localX;
                    int worldY = (sectionY << 4) + localY;
                    int worldZ = (sectionZ << 4) + localZ;
                    cursor.set(worldX, worldY, worldZ);

                    int drawSlot = resolveDrawSlot(appearance);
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
                            Math.min(1.0f, retainedBlock.getAnimationCycle(state)));
                    int instanceSlot = -1;
                    // A preserved triggered instance records the live cycle, not the state-derived one: a
                    // multiblock partner's state packet can lag the trigger that already moved it, and the
                    // stale record would make its later identical trigger miss deduplication and restart.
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
                                this.backend.retrigger(previousSlot, animationCycle >= 0.5f);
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
                                BLOCK_CENTRE,
                                retainedBlock.getOffsetY(state),
                                BLOCK_CENTRE,
                                phase,
                                appearance.animationSpeed(),
                                appearance.tint(),
                                packedLight,
                                retainedBlock.getYawSteps(state),
                                faceLight,
                                cullMask,
                                appearance.triggered(),
                                animationCycle);
                    }
                    instanceSlots.add(instanceSlot);
                    drawSlots.add(drawSlot);
                    instanceSlotsByLocal[localIndex] = instanceSlot;
                    drawSlotsByLocal[localIndex] = drawSlot;
                    animationCyclesByLocal[localIndex] = recordedCycle;
                    statesByLocal[localIndex] = state;
                    // Triggered appearances are driven exclusively by explicit retrigger events (chest
                    // open/close and its multiblock partners), never by state recomputed here - without
                    // this, the flag set on the *previous* SectionEntry by applyTrigger() is discarded the
                    // moment this fresh array replaces it, so the very next rescan (scheduled urgently by
                    // every markBlockChanged) falls through to addInstance() and allocates a brand-new GPU
                    // slot instead of reusing the one already mid-animation, visibly resetting/desyncing it.
                    preserveByLocal[localIndex] = appearance.triggered();
                }
            }
        }
        if (previous != null) {
            releaseSection(previous);
        }
        if (instanceSlots.isEmpty()) {
            return;
        }

        this.sections.put(key, new SectionEntry(
                instanceSlots.toIntArray(), drawSlots.toIntArray(), instanceSlotsByLocal, drawSlotsByLocal,
                animationCyclesByLocal, statesByLocal, preserveByLocal));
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
    private void releaseSection(SectionEntry entry) {
        for (int localIndex = 0; localIndex < entry.instanceSlotsByLocal.length; localIndex++) {
            int instanceSlot = entry.instanceSlotsByLocal[localIndex];
            if (instanceSlot >= 0) {
                this.backend.removeInstance(entry.drawSlotsByLocal[localIndex], instanceSlot);
            }
        }
    }

    private int resolveDrawSlot(ChaosRetainedAppearance appearance) {
        Integer existing = this.drawSlotsByAppearance.get(appearance);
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
                null,
                appearance.boundingRadius());
        this.drawSlotsByAppearance.put(appearance, drawSlot);
        return drawSlot;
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
