package dev.elifian.chaoslib.platform.forge.mixin.render.client;

import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.model.baked.GeoStaticModelData;
import dev.elifian.chaoslib.platform.forge.model.ForgeGeoModelProperties;
import dev.elifian.chaoslib.renderer.block.ChaosBlockModelDataProvider;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.common.extensions.IForgeBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = IForgeBlockEntity.class, remap = false)
abstract class IForgeBlockEntityMixin {

    @Inject(
            method = "getModelData",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void chaos$getModelData(
            CallbackInfoReturnable<ModelData> cir
    ) {
        if (!(this instanceof GeoBlockEntity)) return;

        if (!((Object) this instanceof ChaosBlockModelDataProvider provider)) return;

        GeoStaticModelData.State state = provider.getStaticModelData();

        if (state == null) return;

        cir.setReturnValue(ModelData.builder().with(ForgeGeoModelProperties.STATE, state).build());
    }
}