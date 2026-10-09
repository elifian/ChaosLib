package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;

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
