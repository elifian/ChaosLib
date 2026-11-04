//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityItems;
import dev.elifian.chaoslib.common.engine.render.ChaosMaterial;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/**
 * Retained items of block entities with {@link ChaosBlockEntityItems}: each owner keeps the placements of its last
 * tick, and a new tick's placements are matched to them by key, or by order when they have none. Render thread only.
 */
@ClientOnly
public final class ChaosRetainedItemTracker {
    private static final ResourceLocation MODEL_ID = ResourceLocation.fromNamespaceAndPath("chaoslib", "block_entity_item");
    private static final RenderType RENDER_TYPE = new ChaosMaterial(TextureAtlas.LOCATION_BLOCKS, ChaosMaterial.Mode.CUTOUT).renderType();

    private final Map<BlockEntity, Owner> owners = new IdentityHashMap<>();
    // Draw slots of the current backend allocations by geometry, so a new item skips the backend's draw lookup.
    private final Map<ChaosItemGeometry.Mesh, Integer> drawSlots = new IdentityHashMap<>();
    private final Collector collector = new Collector();

    private record Owner(ChaosBlockEntityItems<BlockEntity> source, int packedLight, List<Item> items) {
    }

    private static final class Item {
        // Placement key, or null for items matched by order.
        private final Object key;
        private final ItemDisplayContext context;
        private final int packedLight;
        private final int instanceSlot;
        private final int drawSlot;
        private final int posePair;
        private final float meshRadius;
        // Pose of the bucket the instance shows or blends to, relative to the block centre.
        private final Matrix4f pose = new Matrix4f();
        private ItemStack stack;
        private int bucket;

        private Item(Object key, ItemStack stack, ItemDisplayContext context, int packedLight, int drawSlot, int instanceSlot, int posePair, float meshRadius, Matrix4fc pose) {
            this.key = key;
            this.stack = stack;
            this.context = context;
            this.packedLight = packedLight;
            this.drawSlot = drawSlot;
            this.instanceSlot = instanceSlot;
            this.posePair = posePair;
            this.meshRadius = meshRadius;
            this.pose.set(pose);
        }

        private void remove(ChaosRetainedRenderBackend backend) {
            backend.removeInstance(this.drawSlot, this.instanceSlot);
            backend.releasePoses(this.posePair, 2);
        }
    }

    /** Whether the last tick drew a stack of this item and components for the block entity. */
    public boolean draws(BlockEntity blockEntity, ItemStack stack) {
        Owner owner = this.owners.get(blockEntity);
        if (owner == null) return false;
        for (Item item : owner.items()) {
            if (ItemStack.isSameItemSameComponents(item.stack, stack)) return true;
        }
        return false;
    }

    void admit(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        Owner owner = new Owner(ChaosBlockEntityItemTypes.resolve(blockEntity.getType()), LevelRenderer.getLightColor(blockEntity.getLevel(), blockEntity.getBlockPos()), new ArrayList<>());
        this.owners.put(blockEntity, owner);
        collect(backend, blockEntity, owner);
    }

    void release(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        Owner owner = this.owners.remove(blockEntity);
        if (owner != null) truncate(backend, owner, 0);
    }

    void tick(ChaosRetainedRenderBackend backend) {
        this.owners.forEach((blockEntity, owner) -> collect(backend, blockEntity, owner));
    }

    /** Forgets every item after the backend lost its allocations. */
    void clear() {
        this.owners.clear();
        this.drawSlots.clear();
    }

    private void collect(ChaosRetainedRenderBackend backend, BlockEntity blockEntity, Owner owner) {
        this.collector.begin(backend, blockEntity, owner);
        owner.source().collect(blockEntity, this.collector);
        truncate(backend, owner, this.collector.index);
    }

    private static void truncate(ChaosRetainedRenderBackend backend, Owner owner, int size) {
        List<Item> items = owner.items();
        for (int i = items.size() - 1; i >= size; i--) items.remove(i).remove(backend);
    }

    // The instance sits at the block centre, so the sphere around it reaches the item's farthest vertex.
    private static float boundingRadius(Matrix4fc pose, float meshRadius, Vector3f scratch) {
        Vector3f scale = pose.getScale(scratch);
        float maxScale = scale.get(scale.maxComponent());
        return pose.getTranslation(scratch).length() + meshRadius * maxScale;
    }

    private final class Collector implements ChaosBlockEntityItems.Placements {
        private final Matrix4f pose = new Matrix4f();
        private final Vector3f scratch = new Vector3f();
        private ChaosRetainedRenderBackend backend;
        private BlockEntity blockEntity;
        private Owner owner;
        private int index;

        private void begin(ChaosRetainedRenderBackend backend, BlockEntity blockEntity, Owner owner) {
            this.backend = backend;
            this.blockEntity = blockEntity;
            this.owner = owner;
            this.index = 0;
        }

        @Override
        public boolean add(ItemStack stack, ItemDisplayContext context, Matrix4fc transform) {
            return add(null, stack, context, transform, this.owner.packedLight());
        }

        @Override
        public boolean add(Object key, ItemStack stack, ItemDisplayContext context, Matrix4fc transform, int packedLight) {
            this.pose.translation(-0.5f, -0.5f, -0.5f).mul(transform);
            List<Item> items = this.owner.items();
            Item previous = key == null ? (this.index < items.size() ? items.get(this.index) : null) : claim(items, key);
            if (previous != null && previous.context == context && ItemStack.isSameItemSameComponents(previous.stack, stack)) {
                previous.stack = stack;
                Item current = previous.packedLight == packedLight ? previous : relight(previous, packedLight);
                if (current != previous) items.set(this.index, current);
                if (!current.pose.equals(this.pose)) move(current);
                this.index++;
                return true;
            }
            ChaosItemGeometry.Mesh mesh = ChaosItemGeometry.mesh(stack, context);
            if (mesh == null) return false;
            Item item = create(mesh, key, stack, context, packedLight);
            if (previous != null) {
                previous.remove(this.backend);
                items.set(this.index, item);
            } else {
                items.add(this.index, item);
            }
            this.index++;
            return true;
        }

        // Moves the unclaimed item with this key to the current index; items before the index are this tick's.
        private Item claim(List<Item> items, Object key) {
            for (int i = this.index; i < items.size(); i++) {
                Item item = items.get(i);
                if (item.key != key) continue;
                if (i != this.index) items.set(i, items.set(this.index, item));
                return item;
            }
            return null;
        }

        // Instances keep their light, so a new one takes over the pose the old one showed and blends on from there.
        private Item relight(Item previous, int packedLight) {
            this.backend.removeInstance(previous.drawSlot, previous.instanceSlot);
            this.backend.writePose(previous.posePair, 0, previous.pose);
            BlockPos pos = this.blockEntity.getBlockPos();
            int instanceSlot = this.backend.addPosedInstance(previous.drawSlot, pos.getX(), pos.getY(), pos.getZ(), previous.posePair, boundingRadius(previous.pose, previous.meshRadius, this.scratch), packedLight);
            return new Item(previous.key, previous.stack, previous.context, packedLight, previous.drawSlot, instanceSlot, previous.posePair, previous.meshRadius, previous.pose);
        }

        private void move(Item item) {
            int bucket = 1 - item.bucket;
            this.backend.writePose(item.posePair, bucket, this.pose);
            this.backend.blendPosedInstance(item.instanceSlot, bucket, boundingRadius(this.pose, item.meshRadius, this.scratch));
            item.bucket = bucket;
            item.pose.set(this.pose);
        }

        private Item create(ChaosItemGeometry.Mesh mesh, Object key, ItemStack stack, ItemDisplayContext context, int packedLight) {
            ChaosRetainedRenderBackend backend = this.backend;
            int drawSlot = ChaosRetainedItemTracker.this.drawSlots.computeIfAbsent(mesh, geometry -> backend.registerPosedDraw(geometry.model(), TextureAtlas.LOCATION_BLOCKS, RENDER_TYPE, null, MODEL_ID, null));
            int posePair = backend.acquirePoses(2);
            backend.writePose(posePair, 0, this.pose);
            backend.writePose(posePair, 1, this.pose);
            BlockPos pos = this.blockEntity.getBlockPos();
            int instanceSlot = backend.addPosedInstance(drawSlot, pos.getX(), pos.getY(), pos.getZ(), posePair, boundingRadius(this.pose, mesh.radius(), this.scratch), packedLight);
            return new Item(key, stack, context, packedLight, drawSlot, instanceSlot, posePair, mesh.radius(), this.pose);
        }
    }
}
