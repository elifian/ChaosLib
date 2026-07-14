package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.network.c2s.GeoMultipartBoneSyncC2SPacket;
import dev.elifian.chaoslib.network.c2s.GeoMultipartMeleeHitHintC2SPacket;
import dev.elifian.chaoslib.network.c2s.GeoMultipartUseHintC2SPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.function.BiConsumer;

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
                onServer(GeoMultipartBoneSyncC2SPacket::handle)
        );
        registrar.playToServer(
                GeoMultipartMeleeHitHintC2SPacket.TYPE,
                GeoMultipartMeleeHitHintC2SPacket.STREAM_CODEC,
                onServer(GeoMultipartMeleeHitHintC2SPacket::handle)
        );
        registrar.playToServer(
                GeoMultipartUseHintC2SPacket.TYPE,
                GeoMultipartUseHintC2SPacket.STREAM_CODEC,
                onServer(GeoMultipartUseHintC2SPacket::handle)
        );
    }

    private static <T extends CustomPacketPayload> IPayloadHandler<T> onServer(BiConsumer<T, ServerPlayer> handler) {
        return (payload, context) -> dispatchOnServer(payload, context, handler);
    }

    private static <T extends CustomPacketPayload> void dispatchOnServer(
            T payload, IPayloadContext context, BiConsumer<T, ServerPlayer> handler) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sender) {
                handler.accept(payload, sender);
            }
        });
    }
}
