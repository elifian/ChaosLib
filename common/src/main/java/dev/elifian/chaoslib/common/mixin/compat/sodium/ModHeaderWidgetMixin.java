//#file-if MC >= 1.21.1
package dev.elifian.chaoslib.common.mixin.compat.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumConfigEntryPoint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.caffeinemc.mods.sodium.client.gui.widgets.OptionListWidget$ModHeaderWidget", remap = false)
abstract class ModHeaderWidgetMixin {
//#if MC >= 26.3
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/gui/VideoSettingsScreen;renderIconWithSpacing(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;IZIIII)I"), require = 0, remap = false)
//#else
    //$$ @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/gui/VideoSettingsScreen;renderIconWithSpacing(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;IZIIII)I"), require = 0, remap = false)
//#endif
    private int chaosLib$useHeaderSizedIcon(GuiGraphicsExtractor graphics, Identifier icon, int color, boolean monochrome, int x, int y, int height, int spacing, Operation<Integer> renderIconWithSpacing) {
        Identifier shownIcon = ChaosSodiumConfigEntryPoint.ICON.equals(icon) ? ChaosSodiumConfigEntryPoint.HEADER_ICON : icon;
        return renderIconWithSpacing.call(graphics, shownIcon, color, monochrome, x, y, height, spacing);
    }
}
