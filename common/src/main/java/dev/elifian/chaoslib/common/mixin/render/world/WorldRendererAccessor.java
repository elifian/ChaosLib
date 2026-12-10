package dev.elifian.chaoslib.common.mixin.render.world;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.state.level.LevelRenderState;
//#else
import net.minecraft.core.BlockPos;
//#endif
//#if MC < 26.3
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.SortedSet;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.server.level.BlockDestructionProgress;
import org.spongepowered.asm.mixin.gen.Invoker;
//#endif

@Mixin(LevelRenderer.class)
public interface WorldRendererAccessor {
//#if MC >= 26.3
    //$$ @Accessor("levelRenderState")
    //$$ LevelRenderState getLevelRenderState();
//#else
    @Accessor("cullingFrustum")
    Frustum getFrustum();

    @Invoker("setBlockDirty")
    void invokeScheduleSectionRender(BlockPos pos, boolean important);

    @Accessor("destructionProgress")
    Long2ObjectMap<SortedSet<BlockDestructionProgress>> getDestructionProgress();
//#endif
}
