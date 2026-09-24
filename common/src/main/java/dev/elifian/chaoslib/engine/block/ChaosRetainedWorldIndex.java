package dev.elifian.chaoslib.engine.block;

import dev.elifian.chaoslib.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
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

@ClientOnly
public final class ChaosRetainedWorldIndex {
    private static final int SECTION_SIZE = 16;
    private static final Direction[] FACE_DIRECTIONS = {
            Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN, Direction.SOUTH, Direction.NORTH
    };

    private final ChaosRetainedRenderBackend backend;
    private final Long2ObjectOpenHashMap<SectionEntry> sections = new Long2ObjectOpenHashMap<>();
    private final LongLinkedOpenHashSet dirtySections = new LongLinkedOpenHashSet();
    private final LongLinkedOpenHashSet urgentSections = new LongLinkedOpenHashSet();
    private final Map<DrawSlotKey, Integer> drawSlotsByAppearance = new HashMap<>();
    private @Nullable ClientLevel level;
    private boolean fullRescanPending;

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

    /**
     * Visits every currently rendered retained-block instance with its world position and {@link
     * BlockState}. Intended for debug visualisation; the {@link BlockPos} passed to {@code consumer} is
     * reused between calls and must not be retained.
     */
    public void forEachTracked(java.util.function.BiConsumer<BlockPos, BlockState> consumer) {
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
                cursor.set(baseX | (localIndex & 15), baseY | ((localIndex >> 8) & 15), baseZ | ((localIndex >> 4) & 15));
                consumer.accept(cursor, state);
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

    public void requestFullRescan() {
        this.fullRescanPending = true;
    }

    public void clear() {
        this.dirtySections.clear();
        this.urgentSections.clear();
        for (Long2ObjectMap.Entry<SectionEntry> entry : this.sections.long2ObjectEntrySet()) {
            releaseSection(entry.getValue());
            this.dirtySections.add(entry.getLongKey());
        }

        this.sections.clear();
        this.drawSlotsByAppearance.clear();
        this.backend.clear();
        this.fullRescanPending = true;
    }

    public int getTrackedSectionCount() {
        return this.sections.size();
    }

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

                    ChaosShaderEffect.Applied appliedEffect = retainedBlock.getShaderEffect(state);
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
                            Math.min(1.0f, retainedBlock.getAnimationCycle(state)));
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
                                retainedBlock.getOffsetX(state),
                                retainedBlock.getOffsetY(state),
                                retainedBlock.getOffsetZ(state),
                                retainedBlock.getScale(state),
                                phase,
                                appearance.animationSpeed(),
                                multiplyTint(appearance.tint(), retainedBlock.getTint(state)),
                                packedLight,
                                retainedBlock.getYawSteps(state),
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
                appearance.boundingRadius());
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
