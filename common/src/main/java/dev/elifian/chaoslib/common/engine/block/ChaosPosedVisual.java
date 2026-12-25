package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** A visual that draws some block entities as {@link ChaosPosedDraw}s; render thread. */
@ClientOnly
public interface ChaosPosedVisual<B extends BlockEntity> extends ChaosBlockEntityVisual<B> {
    /** The posed form of the block entity, or null when it draws through {@link #draw}. */
    @Nullable ChaosPosedDraw<B> posedDraw(B blockEntity);
}
