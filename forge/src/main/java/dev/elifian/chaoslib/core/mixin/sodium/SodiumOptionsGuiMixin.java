package dev.elifian.chaoslib.core.mixin.sodium;

import dev.elifian.chaoslib.core.sodium.ChaosCoreSodiumPage;
import java.util.List;
import me.jellysquid.mods.sodium.client.gui.SodiumOptionsGUI;
import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
import net.minecraft.client.gui.screens.Screen;
import org.embeddedt.embeddium.client.gui.options.OptionIdentifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@SuppressWarnings("removal")
@Mixin(value = SodiumOptionsGUI.class, remap = false)
abstract class SodiumOptionsGuiMixin {
    @Shadow
    @Final
    private List<OptionPage> pages;

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void chaoslib$addCorePage(Screen previousScreen, CallbackInfo ci) {
        this.pages.add(new OptionPage(OptionIdentifier.create("chaoslib_core", "gpu"),
                ChaosCoreSodiumPage.title(), ChaosCoreSodiumPage.groups()));
    }
}
