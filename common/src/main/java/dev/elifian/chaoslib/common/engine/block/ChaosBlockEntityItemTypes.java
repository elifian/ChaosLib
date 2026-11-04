//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.engine.block;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityItems;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;

@ClientOnly
public final class ChaosBlockEntityItemTypes {
    private static final Map<BlockEntityType<?>, ChaosBlockEntityItems<?>> ITEMS = new IdentityHashMap<>();

    private ChaosBlockEntityItemTypes() {
    }

    public static <B extends BlockEntity> void register(BlockEntityType<B> type, ChaosBlockEntityItems<? super B> items) {
        RenderSystem.assertOnRenderThread();
        if (ITEMS.putIfAbsent(type, items) != null) throw new IllegalStateException("Block entity items already registered for " + type);
        ChaosBlockEntityVisuals.captureCapabilities();
    }

    @SuppressWarnings("unchecked")
    static @Nullable ChaosBlockEntityItems<BlockEntity> resolve(BlockEntityType<?> type) {
        return (ChaosBlockEntityItems<BlockEntity>) ITEMS.get(type);
    }

    public static boolean hasItems(BlockEntity blockEntity) {
        return ITEMS.containsKey(blockEntity.getType());
    }

    // Same gate as the visuals, so a block entity's machine parts and items change hands together.
    public static boolean draws(BlockEntity blockEntity) {
        ChaosBlockEntityItems<BlockEntity> items = resolve(blockEntity.getType());
        return items != null && ChaosBlockEntityVisuals.engineDraws(blockEntity) && items.accepts(blockEntity);
    }
}
