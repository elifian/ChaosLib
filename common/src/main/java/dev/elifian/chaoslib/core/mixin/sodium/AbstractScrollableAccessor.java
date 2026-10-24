//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.mixin.sodium;
//$$
//$$ import net.caffeinemc.mods.sodium.client.gui.options.control.AbstractScrollable;
//$$ import net.caffeinemc.mods.sodium.client.gui.widgets.ScrollbarWidget;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.gen.Accessor;
//$$
//$$ @Mixin(value = AbstractScrollable.class, remap = false)
//$$ public interface AbstractScrollableAccessor {
    //$$ @Accessor("scrollbar")
    //$$ ScrollbarWidget chaoslib$scrollbar();
//$$ }
//#endif
