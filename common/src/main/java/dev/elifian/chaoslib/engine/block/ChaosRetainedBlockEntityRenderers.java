package dev.elifian.chaoslib.engine.block;

import dev.elifian.chaoslib.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.platform.ClientOnly;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;

/** Client registry of retained renderer definitions for real block entities. */
@ClientOnly
public final class ChaosRetainedBlockEntityRenderers {
    private static final Map<BlockEntityType<?>, ChaosRetainedRenderer<?, ?>> RENDERERS = new IdentityHashMap<>();

    private ChaosRetainedBlockEntityRenderers() {
    }

    public static <B extends BlockEntity, S> void register(
            BlockEntityType<B> type, ChaosRetainedRenderer<B, S> renderer) {
        Objects.requireNonNull(renderer, "renderer").definition();
        if (RENDERERS.putIfAbsent(Objects.requireNonNull(type, "type"), renderer) != null) {
            throw new IllegalStateException("Population renderer already registered for " + type);
        }
    }

    @SuppressWarnings("unchecked")
    static <B extends BlockEntity, S> @Nullable ChaosRetainedRenderer<B, S> resolve(BlockEntityType<?> type) {
        return (ChaosRetainedRenderer<B, S>) RENDERERS.get(type);
    }
}
