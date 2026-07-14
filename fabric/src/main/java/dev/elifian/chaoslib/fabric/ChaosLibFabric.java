package dev.elifian.chaoslib.fabric;

import dev.elifian.chaoslib.fabric.init.FabricExampleRegistries;
import dev.elifian.chaoslib.network.c2s.GeoMultipartBoneSyncC2SPacket;
import dev.elifian.chaoslib.network.c2s.GeoMultipartMeleeHitHintC2SPacket;
import dev.elifian.chaoslib.network.c2s.GeoMultipartUseHintC2SPacket;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class ChaosLibFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        FabricExampleRegistries.register();

        PayloadTypeRegistry.playC2S().register(GeoMultipartBoneSyncC2SPacket.TYPE, GeoMultipartBoneSyncC2SPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(GeoMultipartMeleeHitHintC2SPacket.TYPE, GeoMultipartMeleeHitHintC2SPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(GeoMultipartUseHintC2SPacket.TYPE, GeoMultipartUseHintC2SPacket.STREAM_CODEC);

        ServerPlayNetworking.registerGlobalReceiver(GeoMultipartBoneSyncC2SPacket.TYPE,
                (payload, context) -> context.server().execute(() -> GeoMultipartBoneSyncC2SPacket.handle(payload, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(GeoMultipartMeleeHitHintC2SPacket.TYPE,
                (payload, context) -> context.server().execute(() -> GeoMultipartMeleeHitHintC2SPacket.handle(payload, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(GeoMultipartUseHintC2SPacket.TYPE,
                (payload, context) -> context.server().execute(() -> GeoMultipartUseHintC2SPacket.handle(payload, context.player())));
    }
}
