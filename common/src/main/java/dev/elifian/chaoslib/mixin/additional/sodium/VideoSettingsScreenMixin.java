//#if MC >= 1.21.1
package dev.elifian.chaoslib.mixin.additional.sodium;

import dev.elifian.chaoslib.compat.sodium.hook.VideoSettingsScreenHooks;
import dev.elifian.chaoslib.compat.sodium.hook.VideoSettingsScreenHooks.ScreenDimensions;
import net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen;
import net.caffeinemc.mods.sodium.client.gui.widgets.PageListWidget;
import net.caffeinemc.mods.sodium.client.util.Dim2i;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = VideoSettingsScreen.class, remap = false)
public abstract class VideoSettingsScreenMixin {
    @Shadow
    private Dim2i dim;

    @Shadow
    private boolean insetX;

    @Shadow
    private boolean insetY;

    @Shadow
    private PageListWidget pageList;

    @Inject(method = "updateScreenDimensions", at = @At("TAIL"))
    private void stretchToFullWidth(CallbackInfo ci) {
        ScreenDimensions dims = VideoSettingsScreenHooks.updateScreenDimensions((Screen) (Object) this, this.dim,
                this.insetX, this.insetY);
        this.dim = dims.dim();
        this.insetX = dims.insetX();
        this.insetY = dims.insetY();
    }

    @ModifyConstant(method = "rebuild", constant = @Constant(intValue = 222))
    private int widenOptionList(int original) {
        return VideoSettingsScreenHooks.widenOptionList(original, (Screen) (Object) this, this.pageList);
    }

    @ModifyConstant(method = "rebuild", constant = @Constant(intValue = 422))
    private int alwaysReserveActionButtonRow(int original) {
        return VideoSettingsScreenHooks.alwaysReserveActionButtonRow(original);
    }
}
//#endif
