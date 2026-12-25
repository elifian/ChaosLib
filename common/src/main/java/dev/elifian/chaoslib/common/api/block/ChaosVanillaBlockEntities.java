package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosChestVisual;
import java.util.function.Function;
import net.minecraft.client.resources.model.Material;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.LidBlockEntity;

/**
 * Engine visuals for mod block entities that reuse a vanilla model with their own textures. ChaosLib draws the vanilla
 * types itself; these calls add mod types to the same model and texture runs.
 */
@ChaosApi.Since("3.1.0")
@ChaosApi.Experimental
public final class ChaosVanillaBlockEntities {
    private ChaosVanillaBlockEntities() {
    }

    /**
     * Draws the type on the vanilla chest model, single or double by the block's chest type, with the lid turning as
     * the vanilla chest renderer turns it. material picks the sprite per block entity and chest type, as
     * Sheets.chooseMaterial does for vanilla; sprites in the chest atlas share one draw with vanilla chests. Same
     * thread and timing as {@link ChaosBlockEntityVisual#register}.
     */
    public static <B extends BlockEntity & LidBlockEntity> void chest(BlockEntityType<B> type, Function<B, Material> material) {
        ChaosBlockEntityVisual.register(type, new ChaosChestVisual<>(material));
    }
}
