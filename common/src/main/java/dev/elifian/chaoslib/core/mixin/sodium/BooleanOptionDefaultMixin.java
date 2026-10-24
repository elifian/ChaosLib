//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.mixin.sodium;
//$$
//$$ import dev.elifian.chaoslib.core.sodium.ChaosSodiumDefaults;
//$$ import net.caffeinemc.mods.sodium.client.config.structure.BooleanOption;
//$$ import net.caffeinemc.mods.sodium.client.config.structure.StatefulOption;
//$$ import net.minecraft.network.chat.Component;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//$$
//$$ @Mixin(value = StatefulOption.class, remap = false)
//$$ abstract class BooleanOptionDefaultMixin {
    //$$ @Inject(method = "getTooltip", at = @At("RETURN"), cancellable = true, remap = false)
    //$$ private void chaosLib$addDefaultLine(CallbackInfoReturnable<Component> cir) {
        //$$ if ((Object) this instanceof BooleanOption option && ChaosSodiumDefaults.defaultValueOf(option) instanceof Boolean defaultValue) {
            //$$ cir.setReturnValue(ChaosSodiumDefaults.withDefaultLine(cir.getReturnValue(), defaultValue));
        //$$ }
    //$$ }
//$$ }
//#endif
