package dev.elifian.chaoslib.mixin.engine.server;

import dev.elifian.chaoslib.api.blockdata.network.BlockNetworks;
import dev.elifian.chaoslib.engine.hook.BlockDataTickHooks;
import dev.elifian.chaoslib.engine.hook.BlockNetworksHolder;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/** Stores the level's {@link BlockNetworks} and ticks them after the level's own tick. */
@Mixin(ServerLevel.class)
abstract class ServerLevelBlockNetworksMixin implements BlockNetworksHolder {
    @Unique
    private BlockNetworks chaoslib$blockNetworks;

    @Override
    public BlockNetworks chaoslib$blockNetworks() {
        return chaoslib$blockNetworks;
    }

    @Override
    public void chaoslib$setBlockNetworks(BlockNetworks networks) {
        chaoslib$blockNetworks = networks;
    }

    @Inject(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("TAIL"))
    private void chaoslib$tickNetworks(BooleanSupplier hasTimeLeft, CallbackInfo info) {
        BlockDataTickHooks.tickNetworks((ServerLevel) (Object) this);
    }
}
