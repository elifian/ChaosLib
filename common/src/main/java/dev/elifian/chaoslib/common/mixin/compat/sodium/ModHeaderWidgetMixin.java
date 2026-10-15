//#if MC >= 1.21.1
package dev.elifian.chaoslib.common.mixin.compat.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumConfigEntryPoint;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.caffeinemc.mods.sodium.client.gui.widgets.OptionListWidget$ModHeaderWidget", remap = false)
abstract class ModHeaderWidgetMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/gui/VideoSettingsScreen;"
            + "renderIconWithSpacing(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/resources/ResourceLocation;"
            + "IZIIII)I"),
            require = 0, remap = false)
    private int chaosLumen$useHeaderSizedIcon(GuiGraphics graphics, ResourceLocation icon, int color,
            boolean monochrome, int x, int y, int height, int spacing, Operation<Integer> renderIconWithSpacing) {
        ResourceLocation shownIcon = ChaosSodiumConfigEntryPoint.ICON.equals(icon)
                ? ChaosSodiumConfigEntryPoint.HEADER_ICON
                : icon;
        return renderIconWithSpacing.call(graphics, shownIcon, color, monochrome, x, y, height, spacing);
    }
}
//#endif
