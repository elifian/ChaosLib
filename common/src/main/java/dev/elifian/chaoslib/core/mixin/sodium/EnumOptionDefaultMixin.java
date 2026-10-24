//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.mixin.sodium;
//$$
//$$ import dev.elifian.chaoslib.core.sodium.ChaosSodiumDefaults;
//$$ import net.caffeinemc.mods.sodium.client.config.structure.EnumOption;
//$$ import net.minecraft.network.chat.Component;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//$$
//$$ @Mixin(value = EnumOption.class, remap = false)
//$$ abstract class EnumOptionDefaultMixin {
    //$$ @Inject(method = "getElementName", at = @At("RETURN"), cancellable = true, remap = false)
    //$$ private void chaosLib$markDefault(Enum<?> element, CallbackInfoReturnable<Component> cir) {
        //$$ if (element != null && element == ChaosSodiumDefaults.defaultValueOf((EnumOption<?>) (Object) this)) {
            //$$ cir.setReturnValue(ChaosSodiumDefaults.markDefault(cir.getReturnValue()));
        //$$ }
    //$$ }
//$$ }
//#endif
