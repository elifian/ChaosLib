//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.engine.block;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityFluids;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;

@ClientOnly
public final class ChaosBlockEntityFluidTypes {
    private static final Map<BlockEntityType<?>, ChaosBlockEntityFluids<?>> FLUIDS = new IdentityHashMap<>();

    private ChaosBlockEntityFluidTypes() {
    }

    public static <B extends BlockEntity> void register(BlockEntityType<B> type, ChaosBlockEntityFluids<? super B> fluids) {
        RenderSystem.assertOnRenderThread();
        if (FLUIDS.putIfAbsent(type, fluids) != null) throw new IllegalStateException("Block entity fluids already registered for " + type);
        ChaosBlockEntityVisuals.captureCapabilities();
    }

    @SuppressWarnings("unchecked")
    static @Nullable ChaosBlockEntityFluids<BlockEntity> resolve(BlockEntityType<?> type) {
        return (ChaosBlockEntityFluids<BlockEntity>) FLUIDS.get(type);
    }

    public static boolean hasFluids(BlockEntity blockEntity) {
        return FLUIDS.containsKey(blockEntity.getType());
    }

    // Shader packs draw engine instances without the vertex hook that clamps a box to its level, so fluids stay on the CPU there.
    public static boolean draws(BlockEntity blockEntity) {
        ChaosBlockEntityFluids<BlockEntity> fluids = resolve(blockEntity.getType());
        return fluids != null && ChaosBlockEntityVisuals.engineDraws(blockEntity) && !ChaosShaderPackRendering.isShaderPackActive() && fluids.accepts(blockEntity);
    }
}
