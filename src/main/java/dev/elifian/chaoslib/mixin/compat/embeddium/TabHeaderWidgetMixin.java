package dev.elifian.chaoslib.mixin.compat.embeddium;

import me.jellysquid.mods.sodium.client.util.Dim2i;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import org.embeddedt.embeddium.gui.frame.tab.TabHeaderWidget;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static dev.elifian.chaoslib.ChaosLib.MOD_ID;

@SuppressWarnings("AddedMixinMembersNamePattern")
@Mixin(value = TabHeaderWidget.class, remap = false)
abstract class TabHeaderWidgetMixin {
    @Unique
    private static final Identifier CHAOSLIB_EMBEDDIUM_LOGO = Identifier.of(MOD_ID, "textures/gui/embeddium_icon.png");
    @Unique
    private static Boolean hasEmbeddiumLogo;

    @Mutable
    @Shadow(remap = false)
    @Final
    private Identifier logoTexture;

    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void useEmbeddiumSpecificLogo(Dim2i dim, String modId, CallbackInfo ci) {
        if (MOD_ID.equals(modId) && hasEmbeddiumLogo()) {
            this.logoTexture = CHAOSLIB_EMBEDDIUM_LOGO;
        }
    }

    @Unique
    private static boolean hasEmbeddiumLogo() {
        if (hasEmbeddiumLogo == null) {
            hasEmbeddiumLogo = MinecraftClient.getInstance()
                    .getResourceManager()
                    .getResource(CHAOSLIB_EMBEDDIUM_LOGO)
                    .isPresent();
        }

        return hasEmbeddiumLogo;
    }
}
