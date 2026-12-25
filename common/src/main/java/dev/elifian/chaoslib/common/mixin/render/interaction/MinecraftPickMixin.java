//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.mixin.render.interaction;

import dev.elifian.chaoslib.common.client.hitbox.ChaosHitboxPicking;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftPickMixin {
    @Inject(method = "pick", at = @At("TAIL"))
    private void chaoslib$pickHitboxParts(float partialTicks, CallbackInfo info) {
        ChaosHitboxPicking.pick((Minecraft) (Object) this, partialTicks);
    }
}
