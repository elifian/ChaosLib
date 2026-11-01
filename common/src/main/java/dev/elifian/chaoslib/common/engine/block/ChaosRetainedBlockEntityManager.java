package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.common.engine.ChaosEnginePhase;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityAppearance;
import dev.elifian.chaoslib.common.engine.render.ChaosMaterial;
import dev.elifian.chaoslib.common.engine.render.ChaosRenderPass;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedDefinition;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.common.loading.GeoModelLoader;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.LightTexture;
//#endif

@ClientOnly
public final class ChaosRetainedBlockEntityManager {
    private record Instance(int drawSlot, int instanceSlot) {
    }

    private final Set<BlockEntity> dirty = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<BlockEntity> removed = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<BlockEntity, List<Instance>> instances = new IdentityHashMap<>();

    public ChaosRetainedBlockEntityManager() {
    }

    public void markDirty(BlockEntity blockEntity) {
        if (blockEntity instanceof ChaosRetainedBlockEntity) {
            synchronized (this.dirty) {
                this.dirty.add(blockEntity);
            }
        }
    }

    public void remove(BlockEntity blockEntity) {
        synchronized (this.dirty) {
            this.dirty.remove(blockEntity);
            this.removed.add(blockEntity);
        }
    }

    public void flush(ChaosRetainedRenderBackend backend) {
        BlockEntity[] dirtyEntities;
        BlockEntity[] removedEntities;
        synchronized (this.dirty) {
            removedEntities = this.removed.toArray(BlockEntity[]::new);
            this.removed.clear();
            dirtyEntities = this.dirty.toArray(BlockEntity[]::new);
            this.dirty.clear();
        }
        for (BlockEntity blockEntity : removedEntities) release(backend, blockEntity);
        for (BlockEntity blockEntity : dirtyEntities) refresh(backend, blockEntity);
    }

    private void release(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        List<Instance> released = this.instances.remove(blockEntity);
        if (released != null) {
            for (Instance instance : released) backend.removeInstance(instance.drawSlot(), instance.instanceSlot());
        }
    }

    @SuppressWarnings("unchecked")
    private void refresh(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        release(backend, blockEntity);
        if (blockEntity.isRemoved() || blockEntity.getLevel() == null || !blockEntity.getLevel().isClientSide()) return;
        ChaosRetainedRenderer<BlockEntity, Object> renderer = ChaosRetainedBlockEntityRenderers.resolve(blockEntity.getType());
        if (renderer == null) return;
        ChaosRetainedDefinition<BlockEntity, Object> definition = renderer.definition();
        Object state = definition.state().apply(blockEntity);
        BlockPos pos = blockEntity.getBlockPos();
        int packedLight = LevelRenderer.getLightColor(blockEntity.getLevel(), pos);
        int[] faceLight = {packedLight, packedLight, packedLight, packedLight, packedLight, packedLight};
        List<Instance> admitted = new ArrayList<>();
        for (ChaosRenderPass<Object> pass : definition.passes()) {
            if (!pass.enabled().test(state)) continue;
            ChaosRetainedEntityAppearance appearance = definition.appearance(state, pass);
            GeoAnimationData animation = appearance.animation() == null ? null : GeoAnimationLoader.load(appearance.animation());
            int drawSlot = backend.registerDraw(GeoModelLoader.load(appearance.model()), animation, appearance.clip(), appearance.texture(), new ChaosMaterial(appearance.texture(), appearance.materialMode()).renderType(), null, appearance.boundingRadius(), appearance.model(), ChaosRetainedAppearance.IDENTITY_ROOT);
            float phase = appearance.phaseByPosition() ? ChaosEnginePhase.forPosition(pos.getX(), pos.getY(), pos.getZ()) : 0.0f;
            int instanceSlot = backend.addInstance(drawSlot, pos.getX(), pos.getY(), pos.getZ(), 0.0f, 0.0f, 0.0f, 1.0f, phase, appearance.animationSpeed(), appearance.tint(), packedLight, 0.0f, faceLight, 0, false, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
            admitted.add(new Instance(drawSlot, instanceSlot));
        }
        if (!admitted.isEmpty()) this.instances.put(blockEntity, List.copyOf(admitted));
    }

    public void clear() {
        synchronized (this.dirty) {
            this.dirty.clear();
            this.removed.clear();
        }
        this.instances.clear();
    }
}
