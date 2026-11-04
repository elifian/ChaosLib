//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.item;

import net.minecraft.client.Minecraft;
import net.minecraft.client.color.item.ItemColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftItemColorsAccessor {
    @Accessor("itemColors")
    ItemColors chaoslib$itemColors();
}
