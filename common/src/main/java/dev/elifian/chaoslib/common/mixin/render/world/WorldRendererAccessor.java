package dev.elifian.chaoslib.common.mixin.render.world;

//#if MC < 26.3
import net.minecraft.client.renderer.culling.Frustum;
//#endif
import net.minecraft.client.renderer.LevelRenderer;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.state.level.LevelRenderState;
//#else
import net.minecraft.core.BlockPos;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
//#if MC < 26.3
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
//#endif
}
