//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.fabric.mixin.compat.sodium;
//$$
//$$ import dev.elifian.chaoslib.fabric.compat.sodium.hook.SodiumOptionsGuiHooks;
//$$ import me.jellysquid.mods.sodium.client.gui.SodiumOptionsGUI;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
//$$ import net.minecraft.client.gui.screens.Screen;
//$$ import org.spongepowered.asm.mixin.Final;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.Shadow;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//$$
//$$ import java.util.List;
//$$
//$$ @Mixin(value = SodiumOptionsGUI.class, remap = false)
//$$ abstract class SodiumOptionsGuiMixin {
    //$$ @Shadow @Final private List<OptionPage> pages;
//$$
    //$$ @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    //$$ private void addChaosLibPages(Screen previousScreen, CallbackInfo ci) {
        //$$ SodiumOptionsGuiHooks.addChaosLibPages(this.pages);
    //$$ }
//$$ }
//#endif
