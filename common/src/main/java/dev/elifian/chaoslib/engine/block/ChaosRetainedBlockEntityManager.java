package dev.elifian.chaoslib.engine.block;

import dev.elifian.chaoslib.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.engine.ChaosEnginePhase;
import dev.elifian.chaoslib.engine.render.ChaosRetainedDefinition;
import dev.elifian.chaoslib.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.engine.render.ChaosRenderPass;
import dev.elifian.chaoslib.engine.entity.ChaosRetainedEntityAppearance;
import dev.elifian.chaoslib.engine.render.ChaosMaterial;
import dev.elifian.chaoslib.loading.GeoModelLoader;
import dev.elifian.chaoslib.platform.ClientOnly;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Render-thread lifecycle bridge from mutable block entities to persistent retained GPU slots. */
@ClientOnly
public final class ChaosRetainedBlockEntityManager {
    private record Instance(int drawSlot, int instanceSlot) {
    }

    private static final Set<BlockEntity> DIRTY = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<BlockEntity> REMOVED = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<BlockEntity, List<Instance>> INSTANCES = new IdentityHashMap<>();

    private ChaosRetainedBlockEntityManager() {
    }

    /** Queues an admission/update. No GL operation occurs on the caller's thread. */
    public static void markDirty(BlockEntity blockEntity) {
        if (blockEntity instanceof ChaosRetainedBlockEntity) {
            synchronized (DIRTY) {
                DIRTY.add(blockEntity);
            }
        }
    }

    /** Queues removal; GPU slots are reclaimed on the render thread. */
    public static void remove(BlockEntity blockEntity) {
        synchronized (DIRTY) {
            DIRTY.remove(blockEntity);
            REMOVED.add(blockEntity);
        }
    }

    /** Applies queued state changes on the render thread before the retained draw. */
    public static void flush(ChaosRetainedRenderBackend backend) {
        BlockEntity[] dirty;
        BlockEntity[] removed;
        synchronized (DIRTY) {
            removed = REMOVED.toArray(BlockEntity[]::new);
            REMOVED.clear();
            dirty = DIRTY.toArray(BlockEntity[]::new);
            DIRTY.clear();
        }
        for (BlockEntity blockEntity : removed) {
            release(backend, blockEntity);
        }
        for (BlockEntity blockEntity : dirty) {
            refresh(backend, blockEntity);
        }
    }

    private static void release(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        List<Instance> instances = INSTANCES.remove(blockEntity);
        if (instances != null) {
            for (Instance instance : instances) {
                backend.removeInstance(instance.drawSlot(), instance.instanceSlot());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void refresh(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        release(backend, blockEntity);
        if (blockEntity.isRemoved() || blockEntity.getLevel() == null || !blockEntity.getLevel().isClientSide) {
            return;
        }
        ChaosRetainedRenderer<BlockEntity, Object> renderer =
                ChaosRetainedBlockEntityRenderers.resolve(blockEntity.getType());
        if (renderer == null) {
            return;
        }
        ChaosRetainedDefinition<BlockEntity, Object> definition = renderer.definition();
        Object state = definition.state().apply(blockEntity);
        BlockPos pos = blockEntity.getBlockPos();
        int packedLight = LevelRenderer.getLightColor(blockEntity.getLevel(), pos);
        int[] faceLight = {packedLight, packedLight, packedLight, packedLight, packedLight, packedLight};
        List<Instance> admitted = new ArrayList<>();
        for (ChaosRenderPass<Object> pass : definition.passes()) {
            if (!pass.enabled().test(state)) {
                continue;
            }
            ChaosRetainedEntityAppearance appearance = definition.appearance(state, pass);
            GeoAnimationData animation = appearance.animation() == null
                    ? null : GeoAnimationLoader.load(appearance.animation());
            int drawSlot = backend.registerDraw(
                    GeoModelLoader.load(appearance.model()), animation, appearance.clip(), appearance.texture(),
                    new ChaosMaterial(appearance.texture(), appearance.materialMode()).renderType(),
                    null,
                    appearance.boundingRadius());
            float phase = appearance.phaseByPosition() ? ChaosEnginePhase.forPosition(pos.getX(), pos.getY(), pos.getZ()) : 0.0f;
            int instanceSlot = backend.addInstance(
                    drawSlot, pos.getX(), pos.getY(), pos.getZ(), 0.0f, 0.0f, 0.0f,
                    phase, appearance.animationSpeed(), appearance.tint(), packedLight, 0, faceLight, 0,
                    false, 0.0f);
            admitted.add(new Instance(drawSlot, instanceSlot));
        }
        if (!admitted.isEmpty()) {
            INSTANCES.put(blockEntity, List.copyOf(admitted));
        }
    }

    /** Drops lifecycle state after the backing scene has already been cleared. */
    public static void clear() {
        synchronized (DIRTY) {
            DIRTY.clear();
            REMOVED.clear();
        }
        INSTANCES.clear();
    }
}
