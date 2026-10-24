//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.mixin.sodium;
//$$
//$$ import dev.elifian.chaoslib.core.sodium.ChaosSodiumDefaults;
//$$ import net.caffeinemc.mods.sodium.client.config.structure.IntegerOption;
//$$ import net.minecraft.network.chat.Component;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//$$
//$$ @Mixin(value = IntegerOption.class, remap = false)
//$$ abstract class IntegerOptionDefaultMixin {
    //$$ @Inject(method = "formatValue", at = @At("RETURN"), cancellable = true, remap = false)
    //$$ private void chaosLib$markDefault(int value, CallbackInfoReturnable<Component> cir) {
        //$$ if (ChaosSodiumDefaults.defaultValueOf((IntegerOption) (Object) this) instanceof Integer defaultValue && defaultValue == value) {
            //$$ cir.setReturnValue(ChaosSodiumDefaults.markDefault(cir.getReturnValue()));
        //$$ }
    //$$ }
//$$ }
//#endif
