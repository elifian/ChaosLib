package dev.elifian.chaoslib.forge.mixin.compat.embeddium;

import dev.elifian.chaoslib.common.ChaosLib;
import me.jellysquid.mods.sodium.client.util.Dim2i;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "org.embeddedt.embeddium.gui.frame.tab.TabHeaderWidget", remap = false)
abstract class TabHeaderWidgetMixin {
    private static final ResourceLocation CHAOSLIB_TAB_ICON = ChaosLib.id("icon/18.png");

    @Shadow
    @Final
    @Mutable
    private ResourceLocation logoTexture;

    @Inject(method = "<init>", at = @At("TAIL"), require = 0, remap = false)
    private void chaosLib$useTabSizedIcon(Dim2i dim, String modId, CallbackInfo ci) {
        if (ChaosLib.MOD_ID.equals(modId)) {
            this.logoTexture = CHAOSLIB_TAB_ICON;
        }
    }
}
