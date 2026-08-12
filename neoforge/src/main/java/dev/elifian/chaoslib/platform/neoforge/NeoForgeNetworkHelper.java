package dev.elifian.chaoslib.platform.neoforge;

import dev.elifian.chaoslib.platform.services.NetworkHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;

public final class NeoForgeNetworkHelper implements NetworkHelper {
    private static final String PROTOCOL_VERSION = "2";
    private static final List<Consumer<PayloadRegistrar>> REGISTRATIONS = new ArrayList<>();

    public static void bind(IEventBus modEventBus) {
        modEventBus.addListener(RegisterPayloadHandlersEvent.class, event -> {
            PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION).optional();
            REGISTRATIONS.forEach(registration -> registration.accept(registrar));
        });
    }

    @Override
    public <T extends CustomPacketPayload> void registerServerbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<FriendlyByteBuf, T> codec,
            BiConsumer<T, ServerPlayer> handler) {
        REGISTRATIONS.add(registrar -> registrar.playToServer(type, codec, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer sender) {
                        handler.accept(payload, sender);
                    }
                })));
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ClientPacketListener listener = Minecraft.getInstance().getConnection();
        if (listener != null && NetworkRegistry.hasChannel(listener, payload.type().id())) {
            PacketDistributor.sendToServer(payload);
        }
    }

    @Override
    public <T extends CustomPacketPayload> void registerClientbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<FriendlyByteBuf, T> codec,
            Consumer<T> handler) {
        REGISTRATIONS.add(registrar -> registrar.playToClient(type, codec, (payload, context) ->
                context.enqueueWork(() -> handler.accept(payload))));
    }

    @Override
    public void sendToTracking(Entity entity, CustomPacketPayload payload) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        double range = entity.getType().clientTrackingRange() * 16.0d;
        double rangeSquared = range * range;
        for (ServerPlayer player : level.players()) {
            if ((player == entity || player.distanceToSqr(entity) <= rangeSquared)
                    && NetworkRegistry.hasChannel(player.connection, payload.type().id())) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        if (NetworkRegistry.hasChannel(player.connection, payload.type().id())) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }
}
