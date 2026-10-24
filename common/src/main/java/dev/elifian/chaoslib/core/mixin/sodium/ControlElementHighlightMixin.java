//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.mixin.sodium;
//$$
//$$ import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//$$ import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//$$ import dev.elifian.chaoslib.core.sodium.ChaosSodiumHighlightedRow;
//$$ import net.caffeinemc.mods.sodium.client.gui.ColorTheme;
//$$ import net.caffeinemc.mods.sodium.client.gui.options.control.ControlElement;
//$$ import net.minecraft.client.gui.GuiGraphics;
//$$ import org.spongepowered.asm.mixin.Final;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.Shadow;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$
//$$ @Mixin(value = ControlElement.class, remap = false)
//$$ abstract class ControlElementHighlightMixin {
    //$$ @Shadow
    //$$ @Final
    //$$ protected ColorTheme theme;
//$$
//#if MC >= 26.3
    //$$ @WrapOperation(method = "extractRenderState", remap = true, at = @At(value = "INVOKE",
//#else
    //$$ @WrapOperation(method = "render", remap = true, at = @At(value = "INVOKE",
//#endif
            //$$ target = "Lnet/caffeinemc/mods/sodium/client/gui/options/control/ControlElement;" + "drawRect(Lnet/minecraft/client/gui/GuiGraphics;IIIII)V"))
    //$$ private void chaosLib$highlightRow(ControlElement element, GuiGraphics graphics, int x1, int y1, int x2, int y2, int color, Operation<Void> drawRect) {
        //$$ drawRect.call(element, graphics, x1, y1, x2, y2, color);
        //$$ if (ChaosSodiumHighlightedRow.isHighlighted(((SodiumOptionAccessor) element.getOption()).chaosLib$id())) {
            //$$ ChaosSodiumHighlightedRow.draw(graphics, element, this.theme);
        //$$ }
    //$$ }
//$$ }
//#endif
