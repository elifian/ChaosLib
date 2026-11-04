//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.renderer.item;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.mixin.render.item.BufferBuilderAccessor;
import dev.elifian.chaoslib.common.mixin.render.item.PatchedDataComponentMapAccessor;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

@ClientOnly
public final class ChaosItemReplay {
    private static final int MAX_MESHES = 1024;
    private static final int MAX_CACHED_VERTICES = 1 << 17;
    private static final boolean SODIUM = Services.PLATFORM.isModLoaded("sodium");
    private static final Map<Key, ChaosItemReplayMesh> MESHES = new HashMap<>();
    private static final Key PROBE = new Key();

    private static int scopeDepth;
    private static int cachedVertices;
    private static boolean recording;

    private ChaosItemReplay() {
    }

    public static void enterScope() {
        scopeDepth++;
    }

    public static void exitScope() {
        if (scopeDepth > 0) scopeDepth--;
    }

    public static void clear() {
        MESHES.clear();
        cachedVertices = 0;
        scopeDepth = 0;
    }

    public static boolean replay(BakedModel model, ItemStack stack, int light, int overlay, PoseStack poseStack, VertexConsumer consumer) {
        if (scopeDepth == 0 || recording || !RenderSystem.isOnRenderThread()) return false;
        if (!isNewEntityBuilder(consumer) || !ChaosEngineConfig.isItemReplayEnabled()) return false;
        ChaosItemReplayMesh mesh = mesh(model, stack);
        if (mesh == ChaosItemReplayMesh.REJECTED) return false;
        if (mesh.vertexCount == 0) return true;

        ChaosItemReplaySink sink = SODIUM ? ChaosItemReplaySodiumSink.open(consumer) : ChaosItemReplayConsumerSink.open(consumer);
        if (sink == null) return false;
        mesh.play(stack, poseStack.last(), overlay, light, sink);
        if (SODIUM) ChaosItemReplaySodiumSink.markSpritesActive(mesh.sprites());
        return true;
    }

    private static boolean isNewEntityBuilder(VertexConsumer consumer) {
        return consumer instanceof BufferBuilder && ((BufferBuilderAccessor) consumer).getFormat() == DefaultVertexFormat.NEW_ENTITY;
    }

    private static ChaosItemReplayMesh mesh(BakedModel model, ItemStack stack) {
        PROBE.set(stack, model);
        ChaosItemReplayMesh mesh = MESHES.get(PROBE);
        PROBE.set(null, null);
        return mesh != null ? mesh : record(model, stack);
    }

    private static ChaosItemReplayMesh record(BakedModel model, ItemStack stack) {
        ChaosItemReplayMesh mesh;
        recording = true;
        try {
            mesh = ChaosItemReplayMesh.record(model, stack);
        } finally {
            recording = false;
        }
        if (MESHES.size() >= MAX_MESHES || cachedVertices + mesh.vertexCount > MAX_CACHED_VERTICES) {
            MESHES.clear();
            cachedVertices = 0;
        }
        Key key = new Key();
        key.set(stack.copyWithCount(1), model);
        MESHES.put(key, mesh);
        cachedVertices += mesh.vertexCount;
        return mesh;
    }

    private static final class Key {
        private ItemStack stack;
        private BakedModel model;
        private int hash;

        void set(ItemStack stack, BakedModel model) {
            this.stack = stack;
            this.model = model;
            this.hash = stack == null ? 0 : 31 * itemHash(stack) + System.identityHashCode(model);
        }

        /**
         * Hashes the item and its component patch, matching {@link ItemStack#isSameItemSameComponents}. The prototype is left out: it
         * is the same for every stack of an item, and hashing it walks all of the item's default components on every replay.
         */
        private static int itemHash(ItemStack stack) {
            if (stack.isEmpty()) return 0;
            return 31 * stack.getItem().hashCode() + ((PatchedDataComponentMapAccessor) stack.getComponents()).chaoslib$patch().hashCode();
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && key.model == model && ItemStack.isSameItemSameComponents(stack, key.stack);
        }
    }
}
