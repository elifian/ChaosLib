package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.network.c2s.GeoMultipartBoneSyncC2SPacket;
import dev.elifian.chaoslib.network.c2s.GeoMultipartMeleeHitHintC2SPacket;
import dev.elifian.chaoslib.network.c2s.GeoMultipartUseHintC2SPacket;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworkRegistries {
    private static final String PROTOCOL_VERSION = "1";

    private ModNetworkRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(ModNetworkRegistries::onRegisterPayloadHandlers);
    }

    private static void onRegisterPayloadHandlers(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);

        registrar.playToServer(
                GeoMultipartBoneSyncC2SPacket.TYPE,
                GeoMultipartBoneSyncC2SPacket.STREAM_CODEC,
                GeoMultipartBoneSyncC2SPacket::handle
        );
        registrar.playToServer(
                GeoMultipartMeleeHitHintC2SPacket.TYPE,
                GeoMultipartMeleeHitHintC2SPacket.STREAM_CODEC,
                GeoMultipartMeleeHitHintC2SPacket::handle
        );
        registrar.playToServer(
                GeoMultipartUseHintC2SPacket.TYPE,
                GeoMultipartUseHintC2SPacket.STREAM_CODEC,
                GeoMultipartUseHintC2SPacket::handle
        );
    }
}
