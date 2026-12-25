package dev.elifian.chaoslib.common.mixin.render.block;

import net.minecraft.client.renderer.blockentity.ChestRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
//#if MC >= 26.3
//$$ import net.minecraft.client.model.object.chest.ChestModel;
//$$ import net.minecraft.client.renderer.MultiblockChestResources;
//#else
import net.minecraft.client.model.geom.ModelPart;
//#endif

@Mixin(ChestRenderer.class)
public interface ChestRendererAccessor {
//#if MC >= 26.3
    //$$ @Accessor("models")
    //$$ MultiblockChestResources<ChestModel> chaoslib$models();
//#else
    @Accessor("lid")
    ModelPart chaoslib$lid();

    @Accessor("bottom")
    ModelPart chaoslib$bottom();

    @Accessor("lock")
    ModelPart chaoslib$lock();

    @Accessor("doubleLeftLid")
    ModelPart chaoslib$doubleLeftLid();

    @Accessor("doubleLeftBottom")
    ModelPart chaoslib$doubleLeftBottom();

    @Accessor("doubleLeftLock")
    ModelPart chaoslib$doubleLeftLock();

    @Accessor("doubleRightLid")
    ModelPart chaoslib$doubleRightLid();

    @Accessor("doubleRightBottom")
    ModelPart chaoslib$doubleRightBottom();

    @Accessor("doubleRightLock")
    ModelPart chaoslib$doubleRightLock();
//#endif
}
