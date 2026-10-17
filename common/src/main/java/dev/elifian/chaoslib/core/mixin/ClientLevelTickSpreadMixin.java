package dev.elifian.chaoslib.core.mixin;

import dev.elifian.chaoslib.common.tick.ChaosClientTickSpreader;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelTickSpreadMixin {
    @Inject(method = "tickEntities", at = @At("HEAD"))
    private void chaoslib$runOverdueSpreadTicks(CallbackInfo info) {
        ChaosClientTickSpreader.beginTick((ClientLevel) (Object) this);
    }

    @Inject(method = "tickEntities", at = @At("TAIL"))
    private void chaoslib$orderSpreadTicks(CallbackInfo info) {
        ChaosClientTickSpreader.endTick();
    }

    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void chaoslib$spreadTick(Entity entity, CallbackInfo info) {
        if (ChaosClientTickSpreader.defer(entity)) {
            info.cancel();
        }
    }
}
