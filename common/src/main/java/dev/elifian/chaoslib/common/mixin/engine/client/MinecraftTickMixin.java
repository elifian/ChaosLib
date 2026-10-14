package dev.elifian.chaoslib.common.mixin.engine.client;

import dev.elifian.chaoslib.common.tick.ChaosClientTicks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftTickMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void chaoslib$countTick(CallbackInfo info) {
        ChaosClientTicks.tick();
    }
}
