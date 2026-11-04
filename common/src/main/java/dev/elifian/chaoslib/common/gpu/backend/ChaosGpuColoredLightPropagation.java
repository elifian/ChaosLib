package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.api.event.ChaosRetainedEvents;
import dev.elifian.chaoslib.common.api.tick.ChaosClock;
import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.engine.block.ChaosColoredLightVolume;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBarrier;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.BeaconBeamBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryUtil;

import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.function.Consumer;

@ClientOnly
public final class ChaosGpuColoredLightPropagation {
    private static final String SHADER = "assets/chaoslib/shaders/internal/light_volume/color_propagate.comp";
    private static final int VOXELS = ChaosGpuLayout.LIGHT_VOLUME_SECTION_VOXELS;
    private static final long PAGE_BYTES = (long) VOXELS * Integer.BYTES;
    private static final int SPREAD_STEPS = 15;
    private static final int PHASE_SEED = 0;
    private static final int PHASE_SPREAD = 1;
    private static final int PHASE_OUTPUT = 2;
    private static final int NO_PAGE = -1;
    private static final ChaosGpuBindings BINDINGS = new ChaosGpuBindings();

    private final Long2IntOpenHashMap pages = new Long2IntOpenHashMap();
    private final IntArrayList freePages = new IntArrayList();
    private final LongOpenHashSet dirty = new LongOpenHashSet();
    private final LongOpenHashSet cleared = new LongOpenHashSet();
    private final LongOpenHashSet lit = new LongOpenHashSet();
    private final LongLinkedOpenHashSet mediumQueue = new LongLinkedOpenHashSet();
    private final LongOpenHashSet unloaded = new LongOpenHashSet();
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private final Reference2IntOpenHashMap<BlockState> ownMediumByState = new Reference2IntOpenHashMap<>();
    private final Consumer<BlockState> paletteScan = this::scanPaletteState;
    private BlockState paletteState;
    private int paletteStates;
    private final IntOpenHashSet changedPages = new IntOpenHashSet();
    private int[][] mediumPages = new int[0][];
    private int[] slotPages = new int[0];
    private boolean slotPagesChanged;
    private int pageCount;
    private int pageCapacity;
    private long appliedSourcesRevision = Long.MIN_VALUE;
    private ChaosGpuBuffer mediumBuffer;
    private ChaosGpuBuffer levelsBuffer;
    private ChaosGpuBuffer pagesBuffer;
    private ChaosGpuBuffer regionBuffer;
    private ChaosGpuPipeline program;
    private IntBuffer mediumUpload = MemoryUtil.memAllocInt(VOXELS);
    private IntBuffer regionUpload = MemoryUtil.memAllocInt(64);
    private int originX;
    private int originY;
    private int originZ;
    private int diameter;
    private int sectionsY;

    ChaosGpuColoredLightPropagation() {
        this.pages.defaultReturnValue(NO_PAGE);
    }

    public static boolean isAvailable() {
        return !ChaosColoredLightVolume.tintsVertices() && ChaosGpuWorldLightVolumeStorage.isSupported() && ChaosGpu.executor().supports(ChaosGpuFeature.COMPUTE);
    }

    boolean hasLight() {
        return !this.pages.isEmpty();
    }

    void reset(int originSectionX, int originSectionY, int originSectionZ, int diameter, int sectionsY) {
        this.pages.clear();
        this.freePages.clear();
        this.pageCount = 0;
        this.dirty.clear();
        this.cleared.clear();
        this.mediumQueue.clear();
        this.unloaded.clear();
        this.appliedSourcesRevision = Long.MIN_VALUE;
        this.diameter = diameter;
        this.sectionsY = sectionsY;
        moveTo(originSectionX, originSectionY, originSectionZ);
        int slots = diameter * diameter * sectionsY;
        if (this.slotPages.length != slots) this.slotPages = new int[slots];
        Arrays.fill(this.slotPages, NO_PAGE);
        this.slotPagesChanged = true;
    }

    void moveTo(int originSectionX, int originSectionY, int originSectionZ) {
        this.originX = originSectionX;
        this.originY = originSectionY;
        this.originZ = originSectionZ;
        this.appliedSourcesRevision = Long.MIN_VALUE;
    }

    void sectionReplaced(int sectionX, int sectionY, int sectionZ) {
        long key = SectionPos.asLong(sectionX, sectionY, sectionZ);
        this.cleared.add(key);
        this.dirty.add(key);
    }

    void update(ClientLevel level, ChaosColoredLightVolume volume, ChaosGpuBuffer colors) {
        volume.drainChanges(position -> blockChanged(level, volume, position));
        uploadChangedPages();
        if (volume.sourcesRevision() != this.appliedSourcesRevision) {
            this.appliedSourcesRevision = volume.sourcesRevision();
            activate(volume.sources());
        }
        retryLoaded(level);
        computeMedia(level, volume);
        if (this.dirty.isEmpty() && this.cleared.isEmpty()) return;
        collectLit();
        if (!this.lit.isEmpty() || !this.cleared.isEmpty()) dispatch(level, colors);
        this.dirty.clear();
        this.cleared.clear();
    }

    private void blockChanged(ClientLevel level, ChaosColoredLightVolume volume, long position) {
        long section = SectionPos.asLong(SectionPos.blockToSectionCoord(BlockPos.getX(position)), SectionPos.blockToSectionCoord(BlockPos.getY(position)), SectionPos.blockToSectionCoord(BlockPos.getZ(position)));
        int page = this.pages.get(section);
        if (page == NO_PAGE || this.mediumQueue.contains(section) || this.unloaded.contains(section)) return;
        this.cursor.set(position);
        int medium = volume.medium(level, this.cursor, level.getBlockState(this.cursor));
        int voxel = (BlockPos.getX(position) & 15) | ((BlockPos.getZ(position) & 15) << 4) | ((BlockPos.getY(position) & 15) << 8);
        int[] voxels = this.mediumPages[page];
        if (voxels[voxel] == medium) return;
        voxels[voxel] = medium;
        this.changedPages.add(page);
        this.dirty.add(section);
    }

    private void uploadChangedPages() {
        if (this.changedPages.isEmpty()) return;
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        for (IntIterator iterator = this.changedPages.iterator(); iterator.hasNext(); ) upload(gpu, iterator.nextInt());
        this.changedPages.clear();
    }

    private void upload(ChaosGpuExecutor gpu, int page) {
        this.mediumUpload.clear();
        this.mediumUpload.put(0, this.mediumPages[page]);
        gpu.writeBuffer(this.mediumBuffer, page * PAGE_BYTES, this.mediumUpload);
    }

    private boolean contains(int sectionX, int sectionY, int sectionZ) {
        return sectionX >= this.originX && sectionX < this.originX + this.diameter && sectionY >= this.originY && sectionY < this.originY + this.sectionsY && sectionZ >= this.originZ && sectionZ < this.originZ + this.diameter;
    }

    private int slot(long section) {
        int ringX = Math.floorMod(SectionPos.x(section), this.diameter);
        int ringY = Math.floorMod(SectionPos.y(section), this.sectionsY);
        int ringZ = Math.floorMod(SectionPos.z(section), this.diameter);
        return ringY + this.sectionsY * (ringX + this.diameter * ringZ);
    }

    private void activate(LongOpenHashSet sources) {
        LongOpenHashSet wanted = new LongOpenHashSet();
        for (LongIterator iterator = sources.iterator(); iterator.hasNext(); ) {
            long source = iterator.nextLong();
            int sectionX = SectionPos.blockToSectionCoord(BlockPos.getX(source));
            int sectionY = SectionPos.blockToSectionCoord(BlockPos.getY(source));
            int sectionZ = SectionPos.blockToSectionCoord(BlockPos.getZ(source));
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (contains(sectionX + dx, sectionY + dy, sectionZ + dz)) {
                            wanted.add(SectionPos.asLong(sectionX + dx, sectionY + dy, sectionZ + dz));
                        }
                    }
                }
            }
        }

        for (ObjectIterator<Long2IntMap.Entry> iterator = this.pages.long2IntEntrySet().fastIterator(); iterator.hasNext(); ) {
            Long2IntMap.Entry entry = iterator.next();
            long section = entry.getLongKey();
            if (wanted.contains(section)) continue;
            this.freePages.add(entry.getIntValue());
            iterator.remove();
            this.mediumQueue.remove(section);
            this.unloaded.remove(section);
            this.slotPages[slot(section)] = NO_PAGE;
            this.slotPagesChanged = true;
            this.dirty.add(section);
            if (contains(SectionPos.x(section), SectionPos.y(section), SectionPos.z(section))) {
                this.cleared.add(section);
            }
        }

        LongArrayList added = new LongArrayList();
        for (LongIterator iterator = wanted.iterator(); iterator.hasNext(); ) {
            long section = iterator.nextLong();
            if (this.pages.containsKey(section)) continue;
            int page = allocatePage();
            this.pages.put(section, page);
            this.slotPages[slot(section)] = page;
            this.slotPagesChanged = true;
            this.dirty.add(section);
            added.add(section);
        }
        Vec3 camera = ChaosGpuWorldLightVolumeStorage.getLastCameraPos();
        int cameraX = SectionPos.blockToSectionCoord(camera.x);
        int cameraY = SectionPos.blockToSectionCoord(camera.y);
        int cameraZ = SectionPos.blockToSectionCoord(camera.z);
        added.sort((a, b) -> Integer.compare(distanceSquared(a, cameraX, cameraY, cameraZ), distanceSquared(b, cameraX, cameraY, cameraZ)));
        this.mediumQueue.addAll(added);
    }

    private static int distanceSquared(long section, int x, int y, int z) {
        int dx = SectionPos.x(section) - x;
        int dy = SectionPos.y(section) - y;
        int dz = SectionPos.z(section) - z;
        return dx * dx + dy * dy + dz * dz;
    }

    private int allocatePage() {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        int page = this.freePages.isEmpty() ? this.pageCount++ : this.freePages.removeInt(this.freePages.size() - 1);
        if (this.pageCount > this.pageCapacity) {
            int capacity = Math.max(64, this.pageCapacity + (this.pageCapacity >> 1));
            ensureBuffers(gpu);
            gpu.resizeBuffer(this.mediumBuffer, capacity * PAGE_BYTES, this.pageCapacity * PAGE_BYTES);
            gpu.resizeBuffer(this.levelsBuffer, capacity * PAGE_BYTES, this.pageCapacity * PAGE_BYTES);
            this.pageCapacity = capacity;
            if (this.mediumPages.length < capacity) this.mediumPages = Arrays.copyOf(this.mediumPages, capacity);
        }
        if (this.mediumPages[page] == null) this.mediumPages[page] = new int[VOXELS];
        Arrays.fill(this.mediumPages[page], ChaosColoredLightVolume.MEDIUM_OPAQUE);
        upload(gpu, page);
        return page;
    }

    private void ensureBuffers(ChaosGpuExecutor gpu) {
        if (this.mediumBuffer != null) return;
        this.mediumBuffer = gpu.createBuffer("ChaosGpuColoredLightPropagation.medium", 0L, ChaosGpuBufferUsage.DYNAMIC);
        this.levelsBuffer = gpu.createBuffer("ChaosGpuColoredLightPropagation.levels", 0L, ChaosGpuBufferUsage.DYNAMIC);
        this.pagesBuffer = gpu.createBuffer("ChaosGpuColoredLightPropagation.pages", 0L, ChaosGpuBufferUsage.DYNAMIC);
        this.regionBuffer = gpu.createBuffer("ChaosGpuColoredLightPropagation.region", 0L, ChaosGpuBufferUsage.DYNAMIC);
    }

    private void retryLoaded(ClientLevel level) {
        for (LongIterator iterator = this.unloaded.iterator(); iterator.hasNext(); ) {
            long section = iterator.nextLong();
            if (level.getChunkSource().hasChunk(SectionPos.x(section), SectionPos.z(section))) {
                iterator.remove();
                this.mediumQueue.add(section);
            }
        }
    }

    private void computeMedia(ClientLevel level, ChaosColoredLightVolume volume) {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        long deadline = ChaosClock.nanos() + ChaosLibClientConfig.rendering().coloredLightBudgetMicros * 1_000L;
        while (!this.mediumQueue.isEmpty() && ChaosClock.nanos() < deadline) {
            long section = this.mediumQueue.removeFirstLong();
            int page = this.pages.get(section);
            if (page == NO_PAGE) continue;
            fillMedium(level, volume, section, this.mediumPages[page]);
            upload(gpu, page);
            this.dirty.add(section);
        }
    }

    private void fillMedium(ClientLevel level, ChaosColoredLightVolume volume, long section, int[] voxels) {
        int sectionX = SectionPos.x(section);
        int sectionY = SectionPos.y(section);
        int sectionZ = SectionPos.z(section);
        if (!level.getChunkSource().hasChunk(sectionX, sectionZ)) {
            this.unloaded.add(section);
            Arrays.fill(voxels, ChaosColoredLightVolume.MEDIUM_OPAQUE);
            return;
        }
        int index = level.getSectionIndexFromSectionY(sectionY);
        if (index < 0 || index >= level.getSectionsCount()) {
            Arrays.fill(voxels, ChaosColoredLightVolume.MEDIUM_OPAQUE);
            return;
        }
        LevelChunkSection blocks = level.getChunk(sectionX, sectionZ).getSection(index);
        boolean moved = volume.hasMovedMediumIn(sectionX, sectionY, sectionZ);
        if (blocks.hasOnlyAir() && !moved) {
            Arrays.fill(voxels, ChaosColoredLightVolume.MEDIUM_AIR);
            return;
        }
        int baseX = SectionPos.sectionToBlockCoord(sectionX);
        int baseY = SectionPos.sectionToBlockCoord(sectionY);
        int baseZ = SectionPos.sectionToBlockCoord(sectionZ);
        if (!moved) {
            this.paletteStates = 0;
            blocks.getStates().getAll(this.paletteScan);
            if (this.paletteStates == 1 && !positionDependent(this.paletteState)) {
                this.cursor.set(baseX, baseY, baseZ);
                Arrays.fill(voxels, volume.ownMedium(level, this.cursor, this.paletteState));
                return;
            }
            fillOwnMedium(level, volume, blocks, baseX, baseY, baseZ, voxels);
            return;
        }
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    this.cursor.set(baseX + x, baseY + y, baseZ + z);
                    voxels[x | (z << 4) | (y << 8)] = volume.medium(level, this.cursor, blocks.getBlockState(x, y, z));
                }
            }
        }
    }

    private void fillOwnMedium(ClientLevel level, ChaosColoredLightVolume volume, LevelChunkSection blocks, int baseX, int baseY, int baseZ, int[] voxels) {
        this.ownMediumByState.clear();
        BlockState previous = null;
        int previousMedium = 0;
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState state = blocks.getBlockState(x, y, z);
                    int medium;
                    if (state == previous) {
                        medium = previousMedium;
                    } else if (positionDependent(state)) {
                        this.cursor.set(baseX + x, baseY + y, baseZ + z);
                        medium = volume.ownMedium(level, this.cursor, state);
                    } else if (this.ownMediumByState.containsKey(state)) {
                        medium = this.ownMediumByState.getInt(state);
                        previous = state;
                        previousMedium = medium;
                    } else {
                        this.cursor.set(baseX + x, baseY + y, baseZ + z);
                        medium = volume.ownMedium(level, this.cursor, state);
                        this.ownMediumByState.put(state, medium);
                        previous = state;
                        previousMedium = medium;
                    }
                    voxels[x | (z << 4) | (y << 8)] = medium;
                }
            }
        }
    }

    private static boolean positionDependent(BlockState state) {
        return state.getBlock().hasDynamicShape() || state.getBlock() instanceof BeaconBeamBlock;
    }

    private void scanPaletteState(BlockState state) {
        this.paletteStates++;
        this.paletteState = state;
    }

    private void collectLit() {
        this.lit.clear();
        for (LongIterator iterator = this.dirty.iterator(); iterator.hasNext(); ) {
            long section = iterator.nextLong();
            int sectionX = SectionPos.x(section);
            int sectionY = SectionPos.y(section);
            int sectionZ = SectionPos.z(section);
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        long neighbour = SectionPos.asLong(sectionX + dx, sectionY + dy, sectionZ + dz);
                        if (this.pages.containsKey(neighbour)) this.lit.add(neighbour);
                    }
                }
            }
        }
        this.cleared.removeAll(this.lit);
    }

    void prepareProgram() {
        if (this.program != null) return;
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        this.program = gpu.createPipeline(ChaosGpuPipelineDescriptor.compute("ChaosGpuColoredLightPropagation", ChaosGpuShaderSource.resource(SHADER)));
        try (ChaosGpuComputePass pass = gpu.beginComputePass("ChaosGpuColoredLightPropagation")) {
            pass.setPipeline(this.program);
        }
    }

    private void dispatch(ClientLevel level, ChaosGpuBuffer colors) {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        ensureBuffers(gpu);
        prepareProgram();
        if (this.slotPagesChanged) {
            this.slotPagesChanged = false;
            IntBuffer table = MemoryUtil.memAllocInt(this.slotPages.length);
            try {
                table.put(this.slotPages).flip();
                if (this.pagesBuffer.size() < (long) this.slotPages.length * Integer.BYTES) {
                    gpu.resizeBuffer(this.pagesBuffer, (long) this.slotPages.length * Integer.BYTES, 0L);
                }
                gpu.writeBuffer(this.pagesBuffer, 0L, table);
            } finally {
                MemoryUtil.memFree(table);
            }
        }

        int litCount = this.lit.size();
        int entries = litCount + this.cleared.size();
        if (this.regionUpload.capacity() < entries * 4) {
            MemoryUtil.memFree(this.regionUpload);
            this.regionUpload = MemoryUtil.memAllocInt(entries * 8);
        }
        this.regionUpload.clear();
        int[] bounds = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        putEntries(this.lit, true, bounds);
        putEntries(this.cleared, false, bounds);
        this.regionUpload.flip();
        if (this.regionBuffer.size() < (long) this.regionUpload.remaining() * Integer.BYTES) {
            gpu.resizeBuffer(this.regionBuffer, (long) this.regionUpload.capacity() * Integer.BYTES, 0L);
        }
        gpu.writeBuffer(this.regionBuffer, 0L, this.regionUpload);

        int groups = VOXELS / ChaosGpuLayout.WORKGROUP_LIGHT_VOLUME;
        try (ChaosGpuComputePass pass = gpu.beginComputePass("ChaosGpuColoredLightPropagation")) {
            pass.setPipeline(this.program);
            pass.bind(BINDINGS.clear()
                    .storage(ChaosGpuLayout.BINDING_LIGHT_VOLUME_COLOR, colors)
                    .storage(ChaosGpuLayout.BINDING_LIGHT_VOLUME_MEDIUM, this.mediumBuffer)
                    .storage(ChaosGpuLayout.BINDING_LIGHT_VOLUME_LEVELS, this.levelsBuffer)
                    .storage(ChaosGpuLayout.BINDING_LIGHT_VOLUME_PAGES, this.pagesBuffer)
                    .storage(ChaosGpuLayout.BINDING_LIGHT_VOLUME_REGION, this.regionBuffer));
            pass.uniformInt3(this.program.uniform("VolumeSections"), this.diameter, this.sectionsY, this.diameter);
            pass.uniformInt3(this.program.uniform("VolumeRing"), Math.floorMod(this.originX, this.diameter), Math.floorMod(this.originY, this.sectionsY), Math.floorMod(this.originZ, this.diameter));
            int phase = this.program.uniform("Phase");
            if (litCount > 0) {
                pass.uniformInt(phase, PHASE_SEED);
                pass.dispatch(groups, litCount, 1);
                pass.uniformInt(phase, PHASE_SPREAD);
                for (int step = 0; step < SPREAD_STEPS; step++) {
                    pass.barrier(ChaosGpuBarrier.SHADER_STORAGE);
                    pass.dispatch(groups, litCount, 1);
                }
                pass.barrier(ChaosGpuBarrier.SHADER_STORAGE);
            }
            pass.uniformInt(phase, PHASE_OUTPUT);
            pass.dispatch(groups, entries, 1);
            pass.barrier(ChaosGpuBarrier.SHADER_STORAGE | ChaosGpuBarrier.TEXTURE_FETCH);
        }
        ChaosRetainedEvents.fireColoredLightChanged(level, new BlockPos(bounds[0], bounds[1], bounds[2]), new BlockPos(bounds[3], bounds[4], bounds[5]));
    }

    private void putEntries(LongOpenHashSet sections, boolean paged, int[] bounds) {
        for (LongIterator iterator = sections.iterator(); iterator.hasNext(); ) {
            long section = iterator.nextLong();
            int sectionX = SectionPos.x(section);
            int sectionY = SectionPos.y(section);
            int sectionZ = SectionPos.z(section);
            this.regionUpload
                    .put(sectionX - this.originX)
                    .put(sectionY - this.originY)
                    .put(sectionZ - this.originZ)
                    .put(paged ? this.pages.get(section) : NO_PAGE);
            bounds[0] = Math.min(bounds[0], SectionPos.sectionToBlockCoord(sectionX));
            bounds[1] = Math.min(bounds[1], SectionPos.sectionToBlockCoord(sectionY));
            bounds[2] = Math.min(bounds[2], SectionPos.sectionToBlockCoord(sectionZ));
            bounds[3] = Math.max(bounds[3], SectionPos.sectionToBlockCoord(sectionX) + 15);
            bounds[4] = Math.max(bounds[4], SectionPos.sectionToBlockCoord(sectionY) + 15);
            bounds[5] = Math.max(bounds[5], SectionPos.sectionToBlockCoord(sectionZ) + 15);
        }
    }

    void close() {
        closeBuffer(this.mediumBuffer);
        closeBuffer(this.levelsBuffer);
        closeBuffer(this.pagesBuffer);
        closeBuffer(this.regionBuffer);
        if (this.program != null) this.program.close();
        this.mediumBuffer = null;
        this.levelsBuffer = null;
        this.pagesBuffer = null;
        this.regionBuffer = null;
        this.program = null;
        this.pageCapacity = 0;
        this.pages.clear();
        this.freePages.clear();
        this.pageCount = 0;
    }

    private static void closeBuffer(ChaosGpuBuffer buffer) {
        if (buffer != null) buffer.close();
    }
}
