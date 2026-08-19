package dev.elifian.chaoslib.platform.fabric.mixin.render.client;

import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.model.baked.GeoStaticModelData;
import dev.elifian.chaoslib.renderer.block.ChaosBlockModelDataProvider;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fabric bridge from ChaosLib's loader-independent static model state
 * to Fabric's block entity render attachment.
 */
@Mixin(value = BlockEntity.class, priority = 1500)
abstract class BlockEntityRenderAttachmentMixin {

    @Inject(
            method = "getRenderAttachmentData",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void chaos$getRenderAttachmentData(
            CallbackInfoReturnable<Object> cir
    ) {
        if (!(this instanceof GeoBlockEntity)) return;

        if (!((Object) this instanceof ChaosBlockModelDataProvider provider)) return;

        GeoStaticModelData.State state = provider.getStaticModelData();

        if (state != null) cir.setReturnValue(state);
    }
}