//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.world;

import dev.elifian.chaoslib.common.renderer.item.ChaosItemReplay;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererItemReplayMixin {
    @Inject(method = "setLevel", at = @At("HEAD"))
    private void chaosClearItemReplay(ClientLevel level, CallbackInfo info) {
        ChaosItemReplay.clear();
    }
}
