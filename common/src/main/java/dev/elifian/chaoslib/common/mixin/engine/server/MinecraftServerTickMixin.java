package dev.elifian.chaoslib.common.mixin.engine.server;

import dev.elifian.chaoslib.common.tick.ChaosServerTicks;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerTickMixin {
    @Inject(method = "tickServer", at = @At("HEAD"))
    private void chaoslib$countTick(BooleanSupplier hasTimeLeft, CallbackInfo info) {
        ChaosServerTicks.tick((MinecraftServer) (Object) this);
    }
}
