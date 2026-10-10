package dev.elifian.chaoslib.forge.mixin.compat.embeddium;

import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "me.jellysquid.mods.sodium.client.gui.console.ConsoleRenderer$ActiveMessage", remap = false)
public interface ConsoleActiveMessageAccessor {
    @Accessor("text")
    Component getText();
}
