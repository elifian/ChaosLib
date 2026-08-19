package dev.elifian.chaoslib.platform.neoforge.mixin.render.client;

import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.model.baked.GeoStaticModelData;
import dev.elifian.chaoslib.platform.neoforge.model.NeoForgeGeoModelProperties;
import dev.elifian.chaoslib.renderer.block.ChaosBlockModelDataProvider;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.extensions.IBlockEntityExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = IBlockEntityExtension.class, remap = false)
interface IBlockEntityExtensionMixin {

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

        cir.setReturnValue(ModelData.of(NeoForgeGeoModelProperties.STATE, state));
    }
}