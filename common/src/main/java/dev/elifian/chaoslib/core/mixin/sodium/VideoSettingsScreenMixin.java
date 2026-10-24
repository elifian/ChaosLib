//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.mixin.sodium;
//$$
//$$ import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
//$$ import dev.elifian.chaoslib.core.sodium.VideoSettingsScreenHooks;
//$$ import dev.elifian.chaoslib.core.sodium.VideoSettingsScreenHooks.ScreenDimensions;
//$$ import net.caffeinemc.mods.sodium.client.config.structure.OptionPage;
//$$ import net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen;
//$$ import net.caffeinemc.mods.sodium.client.gui.widgets.OptionListWidget;
//$$ import net.caffeinemc.mods.sodium.client.gui.widgets.PageListWidget;
//$$ import net.caffeinemc.mods.sodium.client.util.Dim2i;
//$$ import net.minecraft.client.gui.screens.Screen;
//$$ import org.spongepowered.asm.mixin.Final;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.Shadow;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//$$
//$$ @Mixin(value = VideoSettingsScreen.class, remap = false)
//$$ public abstract class VideoSettingsScreenMixin {
    //$$ @Shadow
    //$$ private Dim2i dim;
//$$
    //$$ @Shadow
    //$$ private boolean insetX;
//$$
    //$$ @Shadow
    //$$ private boolean insetY;
//$$
    //$$ @Shadow
    //$$ private PageListWidget pageList;
//$$
    //$$ @Shadow
    //$$ private OptionListWidget optionList;
//$$
    //$$ @Shadow
    //$$ @Final
    //$$ private OptionPage initiallyFocusedPage;
//$$
    //$$ @Inject(method = "updateScreenDimensions", at = @At("TAIL"))
    //$$ private void stretchToFullWidth(CallbackInfo ci) {
        //$$ ScreenDimensions dims = VideoSettingsScreenHooks.updateScreenDimensions((Screen) (Object) this, this.dim, this.insetX, this.insetY);
        //$$ this.dim = dims.dim();
        //$$ this.insetX = dims.insetX();
        //$$ this.insetY = dims.insetY();
    //$$ }
//$$
    //$$ @ModifyExpressionValue(method = "rebuild", at = @At(value = "CONSTANT", args = "intValue=222"))
    //$$ private int widenOptionList(int original) {
        //$$ return VideoSettingsScreenHooks.widenOptionList(original, (Screen) (Object) this, this.pageList);
    //$$ }
//$$
    //$$ @ModifyExpressionValue(method = "rebuild", at = @At(value = "CONSTANT", args = "intValue=422"))
    //$$ private int alwaysReserveActionButtonRow(int original) {
        //$$ return VideoSettingsScreenHooks.alwaysReserveActionButtonRow(original);
    //$$ }
//$$
    //$$ @Inject(method = "rebuild", at = @At("HEAD"))
    //$$ private void rememberScrollBeforeRebuild(CallbackInfo ci) {
        //$$ VideoSettingsScreenHooks.rememberScroll(this.optionList);
    //$$ }
//$$
    //$$ @Inject(method = "onClose", at = @At("HEAD"), remap = true)
    //$$ private void rememberScrollOnClose(CallbackInfo ci) {
        //$$ VideoSettingsScreenHooks.rememberScroll(this.optionList);
    //$$ }
//$$
    //$$ @Inject(method = "init", at = @At("TAIL"), remap = true)
    //$$ private void restoreScroll(CallbackInfo ci) {
        //$$ if (this.initiallyFocusedPage == null) {
            //$$ VideoSettingsScreenHooks.restoreScroll(((AbstractScrollableAccessor) this.optionList).chaoslib$scrollbar());
        //$$ }
    //$$ }
//$$ }
//#endif
