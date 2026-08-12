package dev.elifian.chaoslib.platform.fabric;

//#if MC < 1.21.1
//$$ import dev.elifian.chaoslib.network.ChaosPacket;
//#endif
import dev.elifian.chaoslib.platform.services.NetworkHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
//#if MC >= 1.21.1
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
//#else
//$$ import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
//#endif
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.network.FriendlyByteBuf;
//#if MC >= 1.21.1
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#else
//$$ import net.minecraft.resources.ResourceLocation;
//#endif
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;
//#if MC < 1.21.1
//$$ import java.util.function.Function;
//#endif
import java.util.function.Consumer;
import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;

public final class FabricNetworkHelper implements NetworkHelper {
    private static final List<PendingReceiver<?>> PENDING_CLIENT_RECEIVERS = new ArrayList<>();

    @Override
//#if MC >= 1.21.1
    public <T extends CustomPacketPayload> void registerServerbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<FriendlyByteBuf, T> codec,
            BiConsumer<T, ServerPlayer> handler) {
        PayloadTypeRegistry.playC2S().register(type, codec);
        ServerPlayNetworking.registerGlobalReceiver(type, (payload, context) ->
                handler.accept(payload, context.player()));
//#else
    //$$ public <T extends ChaosPacket> void registerServerbound(
            //$$ ResourceLocation id, Function<FriendlyByteBuf, T> decoder, BiConsumer<T, ServerPlayer> handler) {
        //$$ ServerPlayNetworking.registerGlobalReceiver(id, (server, player, listener, buf, responseSender) -> {
            //$$ T packet = decoder.apply(buf);
            //$$ server.execute(() -> handler.accept(packet, player));
        //$$ });
//#endif
    }

    @Override
//#if MC >= 1.21.1
    public void sendToServer(CustomPacketPayload payload) {
        if (ClientPlayNetworking.canSend(payload.type())) {
            ClientPlayNetworking.send(payload);
//#else
    //$$ public void sendToServer(ChaosPacket packet) {
        //$$ if (!ClientPlayNetworking.canSend(packet.id())) {
            //$$ return;
//#endif
        }
//#if MC < 1.21.1
        //$$ FriendlyByteBuf buf = PacketByteBufs.create();
        //$$ packet.encode(buf);
        //$$ ClientPlayNetworking.send(packet.id(), buf);
//#endif
    }

    @Override
//#if MC >= 1.21.1
    public <T extends CustomPacketPayload> void registerClientbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<FriendlyByteBuf, T> codec,
//#else
    //$$ public <T extends ChaosPacket> void registerClientbound(
            //$$ ResourceLocation id,
            //$$ Function<FriendlyByteBuf, T> decoder,
//#endif
            Consumer<T> handler) {
//#if MC >= 1.21.1
        PayloadTypeRegistry.playS2C().register(type, codec);
        PENDING_CLIENT_RECEIVERS.add(new PendingReceiver<>(type, handler));
//#else
        //$$ PENDING_CLIENT_RECEIVERS.add(new PendingReceiver<>(id, decoder, handler));
//#endif
    }

    @Override
    public void activateClientReceivers() {
        List<PendingReceiver<?>> pending = List.copyOf(PENDING_CLIENT_RECEIVERS);
        PENDING_CLIENT_RECEIVERS.clear();
        for (PendingReceiver<?> receiver : pending) {
            ClientReceivers.register(receiver);
        }
    }

    @Override
//#if MC >= 1.21.1
    public void sendToTracking(Entity entity, CustomPacketPayload payload) {
//#else
    //$$ public void sendToTracking(Entity entity, ChaosPacket packet) {
//#endif
        LinkedHashSet<ServerPlayer> recipients = new LinkedHashSet<>(PlayerLookup.tracking(entity));
        if (entity instanceof ServerPlayer player) {
            recipients.add(player);
        }
        for (ServerPlayer player : recipients) {
//#if MC >= 1.21.1
            if (ServerPlayNetworking.canSend(player, payload.type())) {
                ServerPlayNetworking.send(player, payload);
//#else
            //$$ if (!ServerPlayNetworking.canSend(player, packet.id())) {
                //$$ continue;
//#endif
            }
//#if MC < 1.21.1
            //$$ FriendlyByteBuf buf = PacketByteBufs.create();
            //$$ packet.encode(buf);
            //$$ ServerPlayNetworking.send(player, packet.id(), buf);
//#endif
        }
    }

    @Override
//#if MC >= 1.21.1
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(player, payload.type())) {
            ServerPlayNetworking.send(player, payload);
        }
//#else
    //$$ public void sendToPlayer(ServerPlayer player, ChaosPacket packet) {
        //$$ if (!ServerPlayNetworking.canSend(player, packet.id())) {
            //$$ return;
        //$$ }
        //$$ FriendlyByteBuf buf = PacketByteBufs.create();
        //$$ packet.encode(buf);
        //$$ ServerPlayNetworking.send(player, packet.id(), buf);
//#endif
    }

//#if MC >= 1.21.1
    private record PendingReceiver<T extends CustomPacketPayload>(
            CustomPacketPayload.Type<T> type,
            Consumer<T> handler
    ) {
//#else
    //$$ private record PendingReceiver<T extends ChaosPacket>(
            //$$ ResourceLocation id,
            //$$ Function<FriendlyByteBuf, T> decoder,
            //$$ Consumer<T> handler
    //$$ ) {
//#endif
    }

    /** Holds every reference to client-only networking, so it is loaded on a physical client only. */
    private static final class ClientReceivers {
        private ClientReceivers() {
        }

//#if MC >= 1.21.1
        private static <T extends CustomPacketPayload> void register(PendingReceiver<T> receiver) {
            ClientPlayNetworking.registerGlobalReceiver(receiver.type(), (payload, context) ->
                    context.client().execute(() -> receiver.handler().accept(payload)));
//#else
        //$$ private static <T extends ChaosPacket> void register(PendingReceiver<T> receiver) {
            //$$ ClientPlayNetworking.registerGlobalReceiver(receiver.id(), (client, listener, buf, responseSender) -> {
                //$$ T packet = receiver.decoder().apply(buf);
                //$$ client.execute(() -> receiver.handler().accept(packet));
            //$$ });
//#endif
        }
    }
}
