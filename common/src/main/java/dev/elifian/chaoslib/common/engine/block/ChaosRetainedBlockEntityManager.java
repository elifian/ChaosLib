package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.engine.ChaosEnginePhase;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaVisuals;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityAppearance;
import dev.elifian.chaoslib.common.engine.render.ChaosMaterial;
import dev.elifian.chaoslib.common.engine.render.ChaosRenderPass;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedDefinition;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.common.loading.GeoModelLoader;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.Vec3;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.LightTexture;
//#endif

@ClientOnly
public final class ChaosRetainedBlockEntityManager {
    // Bounds the admission work of one frame, such as the join frame of a base with thousands of chests. Block entities
    // over the budget stay dirty and keep their old instance or their vanilla renderer until a later frame admits them.
    static final int ADMISSIONS_PER_FRAME = 2048;
    private static final Direction[] DIRECTIONS = Direction.values();

    private record Instance(int drawSlot, int instanceSlot) {
    }

    private final Set<BlockEntity> dirty = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<BlockEntity> removed = Collections.newSetFromMap(new IdentityHashMap<>());
    // Block entities of a switched type whose section is meshed again once their refresh ran. Guarded by dirty.
    private final Set<BlockEntity> remesh = Collections.newSetFromMap(new IdentityHashMap<>());
    // Block entities the usual renderer met after the engine stopped drawing them whole; refreshed at the next flush
    // whatever the budget, so the frame the renderer skipped is the only one. Each is added once, since its live
    // residual is cleared first. A list, because an identity map clears its whole grown table every frame. Render thread.
    private final List<BlockEntity> handedBack = new ArrayList<>();
    private final LongSet remeshSections = new LongOpenHashSet();
    // Block entities with a visual by section, kept across clear() so a renderer reload admits them again and a
    // light or block change in their section refreshes their light. Guarded by dirty.
    private final Map<Long, Set<BlockEntity>> visualSections = new HashMap<>();
    private final Map<BlockEntity, List<Instance>> instances = new IdentityHashMap<>();
    private final ChaosRetainedVisualTracker visuals = new ChaosRetainedVisualTracker();
    // Face light of the visual being refreshed; the tracker copies it when it admits.
    private final int[] visualFaceLight = new int[6];
    private int channelTick = -1;
    // Partial tick of the frame being flushed, which posed admissions pose for.
    private float partialTick;
//#if MC >= 1.21.1 && MC < 26.3
    //$$ private final ChaosRetainedItemTracker items = new ChaosRetainedItemTracker();
    //$$ private final ChaosRetainedFluidTracker fluids = new ChaosRetainedFluidTracker();
//#endif

    public ChaosRetainedBlockEntityManager() {
    }

    public void markDirty(BlockEntity blockEntity) {
        boolean tracked = tracks(blockEntity);
        if (!tracked && !(blockEntity instanceof ChaosRetainedBlockEntity)) return;
        synchronized (this.dirty) {
            this.dirty.add(blockEntity);
            if (tracked) this.visualSections.computeIfAbsent(sectionKey(blockEntity), ignored -> Collections.newSetFromMap(new IdentityHashMap<>())).add(blockEntity);
        }
    }

    public void remove(BlockEntity blockEntity) {
        synchronized (this.dirty) {
            this.dirty.remove(blockEntity);
            this.remesh.remove(blockEntity);
            this.removed.add(blockEntity);
            untrack(blockEntity);
        }
    }

    /** Wakes the live visual of a block entity whose channels change without a block state change; render thread. */
    public void markMoving(BlockEntity blockEntity) {
        this.visuals.markMoving(blockEntity);
    }

    public void markSectionDirty(int sectionX, int sectionY, int sectionZ) {
        synchronized (this.dirty) {
            Set<BlockEntity> section = this.visualSections.get(SectionPos.asLong(sectionX, sectionY, sectionZ));
            if (section != null) this.dirty.addAll(section);
        }
    }

    /**
     * Hands the block entities of types whose config switch flipped between the engine and their usual renderer: each
     * is refreshed, and its section is meshed again after that, so a section list never drops a block entity before
     * the engine holds its instance. The other direction ends in {@link ChaosBlockEntityVisuals#skipsRenderer}. Render
     * thread.
     */
    public void switchTypes(Set<BlockEntityType<?>> types) {
        synchronized (this.dirty) {
            for (Set<BlockEntity> section : this.visualSections.values()) {
                for (BlockEntity blockEntity : section) {
                    if (!types.contains(blockEntity.getType())) continue;
                    this.dirty.add(blockEntity);
                    this.remesh.add(blockEntity);
                }
            }
        }
    }

    /** Refreshes at the next flush a block entity the usual renderer draws again from then on; render thread. */
    void handBack(BlockEntity blockEntity) {
        this.handedBack.add(blockEntity);
    }

    private static final BlockEntity[] EMPTY = new BlockEntity[0];

    /** Takes at most limit block entities out of pending; the rest stay for a later frame. */
    static BlockEntity[] drain(Set<BlockEntity> pending, int limit) {
        if (pending.isEmpty()) return EMPTY;
        if (pending.size() <= limit) {
            BlockEntity[] entities = pending.toArray(EMPTY);
            pending.clear();
            return entities;
        }
        BlockEntity[] entities = new BlockEntity[limit];
        Iterator<BlockEntity> iterator = pending.iterator();
        for (int i = 0; i < limit; i++) {
            entities[i] = iterator.next();
            iterator.remove();
        }
        return entities;
    }

    public void flush(ChaosRetainedRenderBackend backend, ChaosWorldRenderContext context) {
        this.partialTick = context.partialTick();
        BlockEntity[] dirtyEntities;
        BlockEntity[] removedEntities;
        boolean isSwitchAdmitted;
        synchronized (this.dirty) {
            removedEntities = drain(this.removed, Integer.MAX_VALUE);
            dirtyEntities = drain(this.dirty, ADMISSIONS_PER_FRAME);
            for (BlockEntity blockEntity : dirtyEntities) {
                if (this.remesh.remove(blockEntity)) this.remeshSections.add(sectionKey(blockEntity));
            }
            isSwitchAdmitted = this.remesh.isEmpty();
        }
        for (BlockEntity blockEntity : removedEntities) release(backend, blockEntity);
        for (BlockEntity blockEntity : this.handedBack) refresh(backend, blockEntity);
        this.handedBack.clear();
        for (BlockEntity blockEntity : dirtyEntities) refresh(backend, blockEntity);
        // The budget spreads a switch over frames in no section order, and a section meshed before its last block
        // entity is admitted would leave the rest drawn by nobody.
        if (isSwitchAdmitted) remeshSections();
        Camera camera = context.camera();
        if (camera != null) this.visuals.pose(backend, context.frustum(), position(camera), ChaosEngineConfig.getBlockRenderDistanceBlocks(), this.partialTick);

        int tick = ChaosEngineConfig.renderTick();
        if (tick == this.channelTick) return;
        this.channelTick = tick;
        this.visuals.tick(backend, tick, Minecraft.getInstance().level.getGameTime());
        ChaosVanillaVisuals.watchLooks();
//#if MC >= 1.21.1 && MC < 26.3
        //$$ this.items.tick(backend);
//#endif
//#if MC >= 1.21.1 && MC < 26.3
        //$$ this.fluids.tick(backend);
//#endif
    }

    private void release(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        List<Instance> released = this.instances.remove(blockEntity);
        if (released != null) {
            for (Instance instance : released) backend.removeInstance(instance.drawSlot(), instance.instanceSlot());
        }
        this.visuals.release(backend, blockEntity);
//#if MC >= 1.21.1 && MC < 26.3
        //$$ this.items.release(backend, blockEntity);
//#endif
//#if MC >= 1.21.1 && MC < 26.3
        //$$ this.fluids.release(backend, blockEntity);
//#endif
    }

    private void refresh(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        if (blockEntity.isRemoved() || blockEntity.getLevel() == null || !blockEntity.getLevel().isClientSide()) {
            release(backend, blockEntity);
            return;
        }
        if (blockEntity instanceof ChaosRetainedBlockEntity) {
            release(backend, blockEntity);
            admitRetained(backend, blockEntity);
            return;
        }
        if (ChaosBlockEntityVisuals.draws(blockEntity)) refreshVisual(backend, blockEntity);
        else if (!awaitsHandBack(blockEntity)) this.visuals.release(backend, blockEntity);
//#if MC >= 1.21.1 && MC < 26.3
        //$$ this.items.release(backend, blockEntity);
//#endif
//#if MC >= 1.21.1 && MC < 26.3
        //$$ this.fluids.release(backend, blockEntity);
//#endif
//#if MC >= 1.21.1 && MC < 26.3
        //$$ if (ChaosBlockEntityItemTypes.draws(blockEntity)) this.items.admit(backend, blockEntity);
//#endif
//#if MC >= 1.21.1 && MC < 26.3
        //$$ if (ChaosBlockEntityFluidTypes.draws(blockEntity)) this.fluids.admit(backend, blockEntity);
//#endif
        if (blockEntity.getLevel() != Minecraft.getInstance().level) {
            synchronized (this.dirty) {
                untrack(blockEntity);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void admitRetained(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        ChaosRetainedRenderer<BlockEntity, Object> renderer = ChaosRetainedBlockEntityRenderers.resolve(blockEntity.getType());
        if (renderer == null) return;
        ChaosRetainedDefinition<BlockEntity, Object> definition = renderer.definition();
        Object state = definition.state().apply(blockEntity);
        BlockPos pos = blockEntity.getBlockPos();
        int packedLight = LevelRenderer.getLightColor(blockEntity.getLevel(), pos);
        int[] faceLight = faceLight(blockEntity.getLevel(), pos);
        List<Instance> admitted = new ArrayList<>();
        for (ChaosRenderPass<Object> pass : definition.passes()) {
            if (!pass.enabled().test(state)) continue;
            ChaosRetainedEntityAppearance appearance = definition.appearance(state, pass);
            GeoAnimationData animation = appearance.animation() == null ? null : GeoAnimationLoader.load(appearance.animation());
            int drawSlot = backend.registerDraw(GeoModelLoader.load(appearance.model()), animation, appearance.clip(), appearance.texture(), new ChaosMaterial(appearance.texture(), appearance.materialMode()).renderType(), null, appearance.boundingRadius(), appearance.model(), ChaosRetainedAppearance.IDENTITY_ROOT, blockEntity.getBlockState().getBlock());
            float phase = appearance.phaseByPosition() ? ChaosEnginePhase.forPosition(pos.getX(), pos.getY(), pos.getZ()) : 0.0f;
            int instanceSlot = backend.addInstance(drawSlot, pos.getX(), pos.getY(), pos.getZ(), 0.0f, 0.0f, 0.0f, 1.0f, phase, appearance.animationSpeed(), appearance.tint(), packedLight, 0.0f, faceLight, 0, false, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
            admitted.add(new Instance(drawSlot, instanceSlot));
        }
        if (!admitted.isEmpty()) this.instances.put(blockEntity, List.copyOf(admitted));
    }

    // A block or light change in the section keeps the instance while the draw holds, so redstone next to a bell
    // field costs a light lookup per bell instead of a new instance.
    private void refreshVisual(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        ChaosBlockEntityVisual<BlockEntity> visual = ChaosBlockEntityVisuals.resolve(blockEntity.getType());
        int tick = ChaosEngineConfig.renderTick();
        ChaosBlockEntityVisual.Residual residual = visual.residual(blockEntity);
        if (visual instanceof ChaosPosedVisual<BlockEntity> posedVisual) {
            ChaosPosedDraw<BlockEntity> posed = posedVisual.posedDraw(blockEntity);
            if (posed != null) {
                int packedLight = this.relight(visual, blockEntity);
                if (this.visuals.keepPosed(backend, blockEntity, posed, packedLight, this.visualFaceLight, residual)) return;
                this.visuals.release(backend, blockEntity);
                this.visuals.admitPosed(backend, blockEntity, visual, posed, layer -> ChaosMaterial.of(layer.texture(), layer.effect()).renderType(), packedLight, this.visualFaceLight, residual, this.partialTick);
                return;
            }
        }
        ChaosBlockEntityVisual.Draw draw = visual.draw(blockEntity);
        int packedLight = this.relight(visual, blockEntity);
        if (this.visuals.keep(backend, blockEntity, draw, packedLight, this.visualFaceLight, residual, tick)) return;
        this.visuals.release(backend, blockEntity);
        this.visuals.admit(backend, blockEntity, visual, draw, ChaosMaterial.of(draw.texture(), draw.effect()).renderType(), packedLight, this.visualFaceLight, residual, tick);
    }

    /**
     * The packed light of a visual's block entity, with the compact light of each face in visualFaceLight. Asked after the
     * draw, whose look reads the properties a texture mod's light override comes from.
     */
    private int relight(ChaosBlockEntityVisual<BlockEntity> visual, BlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        Level level = blockEntity.getLevel();
        int worldLight = LevelRenderer.getLightColor(level, pos);
        int packedLight = visual.light(blockEntity, worldLight);
        if (packedLight != worldLight) {
            Arrays.fill(this.visualFaceLight, ChaosRetainedWorldIndex.compactLight(packedLight));
            return packedLight;
        }
        // The shader picks the face light by the normal after the effect turned the part, so a turning face takes the
        // light the visual assigns to the direction it points at, its own block's unless the visual picks a neighbour.
        for (Direction direction : DIRECTIONS) {
            BlockPos sample = visual.lightPos(blockEntity, direction);
            int light = pos.equals(sample) ? packedLight : LevelRenderer.getLightColor(level, sample);
            this.visualFaceLight[ChaosRetainedWorldIndex.faceBit(direction)] = ChaosRetainedWorldIndex.compactLight(light);
        }
        return packedLight;
    }

    // A block entity the engine drew whole stays out of its section list until the section is meshed again, so its
    // instance stays until the usual renderer meets it there (ChaosBlockEntityVisuals.skipsRenderer).
    private static boolean awaitsHandBack(BlockEntity blockEntity) {
        return ChaosBlockEntityVisuals.liveResidual(blockEntity) == ChaosBlockEntityVisual.Residual.NONE && blockEntity.getLevel() == Minecraft.getInstance().level;
    }

    private void remeshSections() {
        LongIterator sections = this.remeshSections.iterator();
        while (sections.hasNext()) remeshSection(sections.nextLong());
        this.remeshSections.clear();
    }

    // Faces take the light of the block they face, in the compact form the instance table stores, like retained blocks.
    private static int[] faceLight(Level level, BlockPos pos) {
        int[] faceLight = new int[6];
        for (Direction direction : DIRECTIONS) faceLight[ChaosRetainedWorldIndex.faceBit(direction)] = ChaosRetainedWorldIndex.compactLight(LevelRenderer.getLightColor(level, pos.relative(direction)));
        return faceLight;
    }

    private void untrack(BlockEntity blockEntity) {
        long key = sectionKey(blockEntity);
        Set<BlockEntity> section = this.visualSections.get(key);
        if (section != null && section.remove(blockEntity) && section.isEmpty()) this.visualSections.remove(key);
    }

    private static long sectionKey(BlockEntity blockEntity) {
        return SectionPos.asLong(blockEntity.getBlockPos());
    }

    private static void remeshSection(long key) {
//#if MC >= 26.3
        //$$ Minecraft.getInstance().levelExtractor.setSectionDirty(SectionPos.x(key), SectionPos.y(key), SectionPos.z(key));
//#else
        Minecraft.getInstance().levelRenderer.setSectionDirty(SectionPos.x(key), SectionPos.y(key), SectionPos.z(key));
//#endif
    }

    /** Whether the block entity has a visual, retained items or fluids, which the manager keeps track of by section. */
    public static boolean tracks(BlockEntity blockEntity) {
//#if MC >= 1.21.1 && MC < 26.3
        //$$ return ChaosBlockEntityVisuals.hasVisual(blockEntity) || ChaosBlockEntityItemTypes.hasItems(blockEntity) || ChaosBlockEntityFluidTypes.hasFluids(blockEntity);
//#else
        return ChaosBlockEntityVisuals.hasVisual(blockEntity);
//#endif
    }

    /** Drops every instance after the backend lost its allocations; block entities with a visual are admitted again. */
    public void clear() {
        synchronized (this.dirty) {
            this.dirty.clear();
            this.removed.clear();
            this.remesh.clear();
            for (Set<BlockEntity> section : this.visualSections.values()) this.dirty.addAll(section);
        }
        this.handedBack.clear();
        this.instances.clear();
        this.visuals.clear();
//#if MC >= 1.21.1 && MC < 26.3
        //$$ this.items.clear();
//#endif
//#if MC >= 1.21.1 && MC < 26.3
        //$$ this.fluids.clear();
//#endif
        this.channelTick = -1;
    }

    /** Drops every instance and every block entity it knows of, as the player left their level; render thread. */
    public void forgetLevel() {
        synchronized (this.dirty) {
            this.visualSections.clear();
        }
        clear();
    }

    private static Vec3 position(Camera camera) {
//#if MC >= 26.3
        //$$ return camera.position();
//#else
        return camera.getPosition();
//#endif
    }

//#if MC >= 1.21.1 && MC < 26.3
    //$$ public ChaosRetainedItemTracker items() {
        //$$ return this.items;
    //$$ }
//#endif
}
