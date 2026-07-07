package dev.elifian.chaoslib.mixin.compat.embeddium;

import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "me.jellysquid.mods.sodium.client.gui.console.ConsoleRenderer$ActiveMessage", remap = false)
public interface ConsoleActiveMessageAccessor {
    @Accessor("text")
    Text getText();
}
