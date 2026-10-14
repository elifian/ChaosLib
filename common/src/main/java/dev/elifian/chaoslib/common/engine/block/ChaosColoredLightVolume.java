package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.event.ChaosRetainedEvents;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.api.render.ChaosRenderSpaces;
import dev.elifian.chaoslib.common.engine.ChaosEngineSpaces;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuColoredLightPropagation;
import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.function.LongConsumer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import dev.elifian.chaoslib.common.api.light.ChaosLightEmitter;
import dev.elifian.chaoslib.common.api.light.ChaosLightFilter;
import dev.elifian.chaoslib.common.api.light.ChaosLightRegistry;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4d;
import org.joml.Vector3d;

@ClientOnly
public final class ChaosColoredLightVolume {
    private static final int RED_SHIFT = 8;
    private static final int GREEN_SHIFT = 4;
    private static final int CHANNELS = 0xFFF;
    private static final int CHANNEL_MAX = 15;
    private static final int RGB_PRESENT = 1 << 12;
    private static final int FORCE = 1 << 13;
    private static final int FULL_TRANSMITTANCE = CHANNELS;
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int TINT_FULL_TRANSMITTANCE_PEAK = 160;
    private static final int MEDIUM_BLOCKED_SHIFT = 12;
    private static final int MEDIUM_EMISSION_SHIFT = 16;
    public static final int MEDIUM_AIR = (1 << MEDIUM_BLOCKED_SHIFT) | FULL_TRANSMITTANCE;
    public static final int MEDIUM_OPAQUE = CHANNEL_MAX << MEDIUM_BLOCKED_SHIFT;

    private final ChaosRetainedWorldIndex index;
    private final LongOpenHashSet knownSources = new LongOpenHashSet();
    private final LongArrayList gpuChanges = new LongArrayList();
    private volatile Long2IntOpenHashMap voxels = emptyMap();
    private Long2IntOpenHashMap movedSources = emptyMap();
    private Long2IntOpenHashMap nextMovedSources = emptyMap();
    private Long2IntOpenHashMap movedBlockers = emptyMap();
    private Long2IntOpenHashMap nextMovedBlockers = emptyMap();
    private final LongOpenHashSet movedSections = new LongOpenHashSet();
    private final Matrix4d spaceTransform = new Matrix4d();
    private final Vector3d worldPosition = new Vector3d();
    private final BlockPos.MutableBlockPos storedCursor = new BlockPos.MutableBlockPos();
    private Propagation propagation;
    private long lastIndexRevision = Long.MIN_VALUE;
    private long sourcesRevision;
    private boolean gpu;

    public ChaosColoredLightVolume(ChaosRetainedWorldIndex index) {
        this.index = index;
    }

    public void onBlockChanged(ClientLevel level, BlockPos pos) {
        Propagation current = propagationFor(level);
        long key = pos.asLong();
        boolean changed = sourceLight(level.getBlockState(pos)) != 0
                ? this.knownSources.add(key) : this.knownSources.remove(key);
        if (changed) {
            this.sourcesRevision++;
        }
        enqueue(current, key);
    }

    private void enqueue(Propagation current, long key) {
        if (this.gpu) {
            this.gpuChanges.add(key);
        } else {
            current.enqueue(key);
        }
    }

    public void update(ClientLevel level, float partialTick) {
        boolean onGpu = ChaosGpuColoredLightPropagation.isAvailable();
        if (onGpu != this.gpu) {
            this.gpu = onGpu;
            this.propagation = null;
        }
        Propagation current = propagationFor(level);
        long revision = this.index.revision();
        if (revision != this.lastIndexRevision) {
            this.lastIndexRevision = revision;
            reconcileSources(level, current);
            if (!this.gpu) {
                current.dropUnloaded();
            }
        }
        boolean sourcesMoved = refreshMovedSources(level, current, partialTick);
        if (refreshMovedBlockers(level, current, partialTick) || sourcesMoved) {
            collectMovedSections();
        }
        if (this.gpu) {
            return;
        }
        current.retryLoadedBorders();
        current.step(ChaosLibClientConfig.rendering().coloredLightBudgetMicros * 1_000L);

        Published ready = current.takePublished();
        if (ready != null) {
            if (ready.changed() && tintsVertices()) {
                Minecraft.getInstance().levelRenderer.setBlocksDirty(
                        ready.minX(), ready.minY(), ready.minZ(), ready.maxX(), ready.maxY(), ready.maxZ());
            }
            this.voxels = withEmittedSources(ready.voxels());
            if (ready.changed()) {
                ChaosRetainedEvents.fireColoredLightChanged(level,
                        new BlockPos(ready.minX(), ready.minY(), ready.minZ()),
                        new BlockPos(ready.maxX(), ready.maxY(), ready.maxZ()));
            }
        }
    }

    private boolean refreshMovedSources(ClientLevel level, Propagation current, float partialTick) {
        Long2IntOpenHashMap next = this.nextMovedSources;
        next.clear();
        ChaosRenderSpaces.forEachMovedLight(level, partialTick, (storedPos, state, x, y, z, lightLevel, rgb) -> {
            int emission = emission(rgb, lightLevel);
            if (emission != 0) {
                next.mergeInt(BlockPos.asLong(Mth.floor(x), Mth.floor(y), Mth.floor(z)), emission,
                        ChaosColoredLightVolume::max);
            }
        });
        if (next.equals(this.movedSources)) {
            return false;
        }
        enqueueDifferences(current, this.movedSources, next);
        this.nextMovedSources = this.movedSources;
        this.movedSources = next;
        this.sourcesRevision++;
        return true;
    }

    private boolean refreshMovedBlockers(ClientLevel level, Propagation current, float partialTick) {
        Long2IntOpenHashMap next = this.nextMovedBlockers;
        next.clear();
        this.index.forEachMovedBlockerSection((section, positions) -> {
            if (!ChaosEngineSpaces.storageToWorld(level, SectionPos.x(section), SectionPos.y(section),
                    SectionPos.z(section), partialTick, this.spaceTransform)) {
                return;
            }
            for (long position : positions) {
                BlockPos stored = this.storedCursor.set(position);
                int occlusion = blockerOcclusion(level, stored, level.getBlockState(stored));
                if (occlusion == 0) {
                    continue;
                }
                this.spaceTransform.transformPosition(this.worldPosition.set(
                        stored.getX() + 0.5, stored.getY() + 0.5, stored.getZ() + 0.5));
                long key = BlockPos.asLong(Mth.floor(this.worldPosition.x), Mth.floor(this.worldPosition.y),
                        Mth.floor(this.worldPosition.z));
                next.mergeInt(key, occlusion, ChaosColoredLightVolume::denser);
            }
        });
        if (next.equals(this.movedBlockers)) {
            return false;
        }
        enqueueDifferences(current, this.movedBlockers, next);
        this.nextMovedBlockers = this.movedBlockers;
        this.movedBlockers = next;
        return true;
    }

    private void enqueueDifferences(Propagation current, Long2IntOpenHashMap previous, Long2IntOpenHashMap next) {
        for (Long2IntOpenHashMap.Entry entry : previous.long2IntEntrySet()) {
            if (next.get(entry.getLongKey()) != entry.getIntValue()) {
                enqueue(current, entry.getLongKey());
            }
        }
        for (LongIterator iterator = next.keySet().iterator(); iterator.hasNext(); ) {
            long key = iterator.nextLong();
            if (!previous.containsKey(key)) {
                enqueue(current, key);
            }
        }
    }

    private void collectMovedSections() {
        this.movedSections.clear();
        for (LongIterator iterator = this.movedSources.keySet().iterator(); iterator.hasNext(); ) {
            this.movedSections.add(SectionPos.blockToSection(iterator.nextLong()));
        }
        for (LongIterator iterator = this.movedBlockers.keySet().iterator(); iterator.hasNext(); ) {
            this.movedSections.add(SectionPos.blockToSection(iterator.nextLong()));
        }
    }

    public boolean hasMovedMediumIn(int sectionX, int sectionY, int sectionZ) {
        return this.movedSections.contains(SectionPos.asLong(sectionX, sectionY, sectionZ));
    }

    private int emissionAt(long key, BlockState state) {
        return max(sourceLight(state), this.movedSources.get(key));
    }

    private Long2IntOpenHashMap withEmittedSources(Long2IntOpenHashMap voxels) {
        Long2IntOpenHashMap emitted = new Long2IntOpenHashMap();
        for (LongIterator iterator = this.knownSources.iterator(); iterator.hasNext(); ) {
            long key = iterator.nextLong();
            if (!voxels.containsKey(key)) {
                continue;
            }
            int x = BlockPos.getX(key);
            int y = BlockPos.getY(key);
            int z = BlockPos.getZ(key);
            int outgoing = 0;
            for (Direction direction : DIRECTIONS) {
                long neighbour = BlockPos.asLong(x + direction.getStepX(), y + direction.getStepY(),
                        z + direction.getStepZ());
                if (!this.knownSources.contains(neighbour)) {
                    outgoing = max(outgoing, voxels.get(neighbour));
                }
            }
            emitted.put(key, outgoing);
        }
        for (Long2IntOpenHashMap.Entry entry : emitted.long2IntEntrySet()) {
            if (entry.getIntValue() == 0) {
                voxels.remove(entry.getLongKey());
            } else {
                voxels.put(entry.getLongKey(), entry.getIntValue());
            }
        }
        return voxels;
    }

    public static boolean tintsVertices() {
        return !Services.PLATFORM.isModLoaded("sodium") && !Services.PLATFORM.isModLoaded("embeddium");
    }

    public boolean onGpu() {
        return this.gpu;
    }

    public LongOpenHashSet sources() {
        if (this.movedSources.isEmpty()) {
            return this.knownSources;
        }
        LongOpenHashSet sources = new LongOpenHashSet(this.knownSources);
        sources.addAll(this.movedSources.keySet());
        return sources;
    }

    public long sourcesRevision() {
        return this.sourcesRevision;
    }

    public void drainChanges(LongConsumer consumer) {
        for (int index = 0; index < this.gpuChanges.size(); index++) {
            consumer.accept(this.gpuChanges.getLong(index));
        }
        this.gpuChanges.clear();
    }

    public int medium(ClientLevel level, BlockPos pos, BlockState state) {
        return ((emissionAt(pos.asLong(), state) & CHANNELS) << MEDIUM_EMISSION_SHIFT) | occlusion(level, pos, state);
    }

    private int occlusion(ClientLevel level, BlockPos pos, BlockState state) {
        int blocked = Math.min(CHANNEL_MAX, Math.max(1, state.getLightBlock(level, pos)));
        int own = (blocked << MEDIUM_BLOCKED_SHIFT) | transmittance(level, pos, state);
        int moved = this.movedBlockers.get(pos.asLong());
        return moved == 0 ? own : denser(own, moved);
    }

    private static int blockerOcclusion(ClientLevel level, BlockPos pos, BlockState state) {
        int blocked = Math.min(CHANNEL_MAX, state.getLightBlock(level, pos));
        int limit = transmittance(level, pos, state);
        if (blocked == 0 && limit == FULL_TRANSMITTANCE) {
            return 0;
        }
        return (Math.max(1, blocked) << MEDIUM_BLOCKED_SHIFT) | limit;
    }

    private static int denser(int first, int second) {
        return (Math.max(channel(first, MEDIUM_BLOCKED_SHIFT), channel(second, MEDIUM_BLOCKED_SHIFT))
                << MEDIUM_BLOCKED_SHIFT)
                | (Math.min(channel(first, RED_SHIFT), channel(second, RED_SHIFT)) << RED_SHIFT)
                | (Math.min(channel(first, GREEN_SHIFT), channel(second, GREEN_SHIFT)) << GREEN_SHIFT)
                | Math.min(channel(first, 0), channel(second, 0));
    }

    public static int sample(BlockAndTintGetter level, BlockPos pos) {
        if (!(level instanceof ClientLevel)) {
            return 0xFFFFFF;
        }
        ChaosColoredLightVolume volume = ChaosEngine.getColoredLightVolume();
        if (volume == null) {
            return 0xFFFFFF;
        }
        int packed = volume.voxels.get(pos.asLong());
        int brightest = unpackLevel(packed);
        if (brightest == 0) {
            return 0xFFFFFF;
        }
        brightest = Math.max(brightest, level.getBrightness(LightLayer.BLOCK, pos));
        return ((channel(packed, RED_SHIFT) * 255 / brightest) << 16)
                | ((channel(packed, GREEN_SHIFT) * 255 / brightest) << 8)
                | (channel(packed, 0) * 255 / brightest);
    }

    public Long2IntOpenHashMap voxelSnapshot() {
        return this.voxels;
    }

    public static int unpackColor(int packed) {
        return ((channel(packed, RED_SHIFT) * 17) << 16)
                | ((channel(packed, GREEN_SHIFT) * 17) << 8)
                | (channel(packed, 0) * 17);
    }

    public static int unpackLevel(int packed) {
        return Math.max(channel(packed, RED_SHIFT),
                Math.max(channel(packed, GREEN_SHIFT), channel(packed, 0)));
    }

    private Propagation propagationFor(ClientLevel level) {
        if (this.propagation == null || this.propagation.level != level) {
            this.propagation = new Propagation(level);
            this.knownSources.clear();
            this.movedSources.clear();
            this.movedBlockers.clear();
            this.movedSections.clear();
            this.gpuChanges.clear();
            this.sourcesRevision++;
            this.lastIndexRevision = Long.MIN_VALUE;
            this.voxels = emptyMap();
        }
        return this.propagation;
    }

    private void reconcileSources(ClientLevel level, Propagation current) {
        LongOpenHashSet tracked = new LongOpenHashSet();
        this.index.forEachTracked((pos, state) -> {
            if (sourceLight(state) != 0) {
                tracked.add(pos.asLong());
            }
        });
        this.index.forEachLightSource(key -> tracked.add(key));

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (LongIterator iterator = this.knownSources.iterator(); iterator.hasNext(); ) {
            long key = iterator.nextLong();
            if (tracked.contains(key)) {
                continue;
            }
            cursor.set(BlockPos.getX(key), BlockPos.getY(key), BlockPos.getZ(key));
            if (sourceLight(level.getBlockState(cursor)) == 0) {
                iterator.remove();
                this.sourcesRevision++;
                enqueue(current, key);
            }
        }
        for (LongIterator iterator = tracked.iterator(); iterator.hasNext(); ) {
            long key = iterator.nextLong();
            if (this.knownSources.add(key)) {
                this.sourcesRevision++;
                enqueue(current, key);
            }
        }
    }

    static int sourceLight(BlockState state) {
        int emission = state.getLightEmission();
        if (emission <= 0) {
            return 0;
        }
        int color = ChaosLightRegistry.emittedColor(state);
        if (color == ChaosLightEmitter.NONE && state.getBlock() instanceof ChaosRetainedBlock retained) {
            int own = retained.getLightColor(state);
            color = own == ChaosRetainedBlock.NO_LIGHT_COLOR ? ChaosLightEmitter.NONE : own;
        }
        return color == ChaosLightEmitter.NONE ? 0 : emission(color, emission);
    }

    private static int emission(int color, int lightLevel) {
        int red = (((color >> 16) & 255) >> 4) * lightLevel / 15;
        int green = (((color >> 8) & 255) >> 4) * lightLevel / 15;
        int blue = ((color & 255) >> 4) * lightLevel / 15;
        int channels = (red << RED_SHIFT) | (green << GREEN_SHIFT) | blue;
        return channels != 0 ? RGB_PRESENT | channels : 0;
    }

    private static int transmittance(ClientLevel level, BlockPos pos, BlockState state) {
        int rgb = ChaosLightRegistry.filterColor(level, pos, state);
        if (rgb == ChaosLightFilter.NONE) {
            return FULL_TRANSMITTANCE;
        }
        int red = (rgb >> 16) & 255;
        int green = (rgb >> 8) & 255;
        int blue = rgb & 255;
        int peak = Math.max(red, Math.max(green, blue));
        if (peak == 0) {
            return FULL_TRANSMITTANCE;
        }
        int scale = peak * Math.min(peak, TINT_FULL_TRANSMITTANCE_PEAK);
        int full = peak * TINT_FULL_TRANSMITTANCE_PEAK;
        return (((red * 15 * scale / peak + full / 2) / full) << RED_SHIFT)
                | (((green * 15 * scale / peak + full / 2) / full) << GREEN_SHIFT)
                | ((blue * 15 * scale / peak + full / 2) / full);
    }

    private static int channel(int packed, int shift) {
        return (packed >> shift) & 15;
    }

    private static int pack(int red, int green, int blue) {
        int channels = (red << RED_SHIFT) | (green << GREEN_SHIFT) | blue;
        return channels != 0 ? RGB_PRESENT | channels : 0;
    }

    private static int max(int previous, int candidate) {
        return pack(
                Math.max(channel(previous, RED_SHIFT), channel(candidate, RED_SHIFT)),
                Math.max(channel(previous, GREEN_SHIFT), channel(candidate, GREEN_SHIFT)),
                Math.max(channel(previous, 0), channel(candidate, 0)));
    }

    private static Long2IntOpenHashMap emptyMap() {
        Long2IntOpenHashMap map = new Long2IntOpenHashMap();
        map.defaultReturnValue(0);
        return map;
    }

    private record Published(Long2IntOpenHashMap voxels, boolean changed,
            int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
    }

    private final class Propagation {
        private final ClientLevel level;
        private final LongArrayFIFOQueue pendingChanges = new LongArrayFIFOQueue();
        private final LongArrayFIFOQueue pendingRepropagation = new LongArrayFIFOQueue();
        private final Long2IntOpenHashMap light = emptyMap();
        private final Long2ObjectOpenHashMap<LongOpenHashSet> waitingChunks = new Long2ObjectOpenHashMap<>();
        private final LongArrayFIFOQueue decreasePositions = new LongArrayFIFOQueue();
        private final IntArrayFIFOQueue decreaseValues = new IntArrayFIFOQueue();
        private final LongArrayFIFOQueue increasePositions = new LongArrayFIFOQueue();
        private final IntArrayFIFOQueue increaseValues = new IntArrayFIFOQueue();
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        private Published published;
        private boolean changed;
        private int minX, minY, minZ, maxX, maxY, maxZ;

        private Propagation(ClientLevel level) {
            this.level = level;
        }

        private void enqueue(long key) {
            this.pendingChanges.enqueue(key);
        }

        private Published takePublished() {
            Published ready = this.published;
            this.published = null;
            return ready;
        }

        private void dropUnloaded() {
            for (Long2IntOpenHashMap.Entry entry : this.light.long2IntEntrySet()) {
                long key = entry.getLongKey();
                if (!isLoaded(BlockPos.getX(key), BlockPos.getZ(key))) {
                    this.pendingChanges.enqueue(key);
                }
            }
        }

        private void retryLoadedBorders() {
            for (ObjectIterator<Long2ObjectOpenHashMap.Entry<LongOpenHashSet>> iterator =
                    this.waitingChunks.long2ObjectEntrySet().fastIterator(); iterator.hasNext(); ) {
                Long2ObjectOpenHashMap.Entry<LongOpenHashSet> entry = iterator.next();
                long chunk = entry.getLongKey();
                if (!this.level.getChunkSource().hasChunk(ChunkPos.getX(chunk), ChunkPos.getZ(chunk))) {
                    continue;
                }
                for (LongIterator cells = entry.getValue().iterator(); cells.hasNext(); ) {
                    this.pendingRepropagation.enqueue(cells.nextLong());
                }
                iterator.remove();
            }
        }

        private boolean isLoaded(int x, int z) {
            return this.level.getChunkSource().hasChunk(x >> 4, z >> 4);
        }

        private void step(long budgetNanos) {
            if (this.decreasePositions.isEmpty() && this.increasePositions.isEmpty()) {
                if (this.pendingChanges.isEmpty() && this.pendingRepropagation.isEmpty()) {
                    return;
                }
                while (!this.pendingChanges.isEmpty()) {
                    long key = this.pendingChanges.dequeueLong();
                    this.decreasePositions.enqueue(key);
                    this.decreaseValues.enqueue(this.light.get(key) | FORCE);
                }
                while (!this.pendingRepropagation.isEmpty()) {
                    long key = this.pendingRepropagation.dequeueLong();
                    int value = this.light.get(key);
                    if (value != 0) {
                        this.increasePositions.enqueue(key);
                        this.increaseValues.enqueue(value | FORCE);
                    }
                }
            }

            long deadline = System.nanoTime() + budgetNanos;
            int operations = 0;
            while (!this.decreasePositions.isEmpty()) {
                decrease(this.decreasePositions.dequeueLong(), this.decreaseValues.dequeueInt());
                if ((++operations & 255) == 0 && System.nanoTime() > deadline) {
                    return;
                }
            }
            while (!this.increasePositions.isEmpty()) {
                increase(this.increasePositions.dequeueLong(), this.increaseValues.dequeueInt());
                if ((++operations & 255) == 0 && System.nanoTime() > deadline) {
                    return;
                }
            }

            if (this.changed) {
                Long2IntOpenHashMap snapshot = new Long2IntOpenHashMap(this.light);
                snapshot.defaultReturnValue(0);
                this.published = new Published(snapshot, true,
                        this.minX, this.minY, this.minZ, this.maxX, this.maxY, this.maxZ);
                this.changed = false;
            }
        }

        private void decrease(long key, int request) {
            int old = this.light.get(key);
            if ((request & FORCE) == 0 && old == 0) {
                return;
            }
            if (old != 0) {
                this.light.remove(key);
                markChanged(key);
            }

            int x = BlockPos.getX(key);
            int y = BlockPos.getY(key);
            int z = BlockPos.getZ(key);
            this.cursor.set(x, y, z);
            int emission = emissionAt(key, this.level.getBlockState(this.cursor));
            if (emission != 0) {
                this.increasePositions.enqueue(key);
                this.increaseValues.enqueue(emission);
            }

            int next = pack(
                    Math.max(0, channel(request, RED_SHIFT) - 1),
                    Math.max(0, channel(request, GREEN_SHIFT) - 1),
                    Math.max(0, channel(request, 0) - 1));
            for (Direction direction : DIRECTIONS) {
                long neighbour = BlockPos.asLong(
                        x + direction.getStepX(), y + direction.getStepY(), z + direction.getStepZ());
                if (next != 0) {
                    this.decreasePositions.enqueue(neighbour);
                    this.decreaseValues.enqueue(next);
                } else {
                    int neighbourLight = this.light.get(neighbour);
                    if (neighbourLight != 0) {
                        this.increasePositions.enqueue(neighbour);
                        this.increaseValues.enqueue(neighbourLight | FORCE);
                    }
                }
            }
        }

        private void increase(long key, int request) {
            int old = this.light.get(key);
            int merged = max(old, request);
            if ((request & FORCE) == 0 && merged == old) {
                return;
            }
            if (merged != old) {
                this.light.put(key, merged);
                markChanged(key);
            }

            int x = BlockPos.getX(key);
            int y = BlockPos.getY(key);
            int z = BlockPos.getZ(key);
            for (Direction direction : DIRECTIONS) {
                int nx = x + direction.getStepX();
                int ny = y + direction.getStepY();
                int nz = z + direction.getStepZ();
                if (this.level.isOutsideBuildHeight(ny)) {
                    continue;
                }
                if (!isLoaded(nx, nz)) {
                    this.waitingChunks
                            .computeIfAbsent(ChunkPos.asLong(nx >> 4, nz >> 4), chunk -> new LongOpenHashSet())
                            .add(key);
                    continue;
                }
                this.cursor.set(nx, ny, nz);
                int occlusion = occlusion(this.level, this.cursor, this.level.getBlockState(this.cursor));
                int next = attenuate(request, channel(occlusion, MEDIUM_BLOCKED_SHIFT), occlusion & CHANNELS);
                if (next != 0) {
                    this.increasePositions.enqueue(BlockPos.asLong(nx, ny, nz));
                    this.increaseValues.enqueue(next);
                }
            }
        }

        private static int attenuate(int request, int blocked, int limit) {
            int level = unpackLevel(request);
            int remaining = level - blocked;
            if (remaining <= 0) {
                return 0;
            }
            int divisor = level * CHANNEL_MAX;
            return pack(
                    (channel(request, RED_SHIFT) * remaining * channel(limit, RED_SHIFT) + divisor / 2) / divisor,
                    (channel(request, GREEN_SHIFT) * remaining * channel(limit, GREEN_SHIFT) + divisor / 2) / divisor,
                    (channel(request, 0) * remaining * channel(limit, 0) + divisor / 2) / divisor);
        }

        private void markChanged(long key) {
            int x = BlockPos.getX(key);
            int y = BlockPos.getY(key);
            int z = BlockPos.getZ(key);
            if (!this.changed) {
                this.minX = this.maxX = x;
                this.minY = this.maxY = y;
                this.minZ = this.maxZ = z;
                this.changed = true;
                return;
            }
            this.minX = Math.min(this.minX, x);
            this.minY = Math.min(this.minY, y);
            this.minZ = Math.min(this.minZ, z);
            this.maxX = Math.max(this.maxX, x);
            this.maxY = Math.max(this.maxY, y);
            this.maxZ = Math.max(this.maxZ, z);
        }
    }
}
