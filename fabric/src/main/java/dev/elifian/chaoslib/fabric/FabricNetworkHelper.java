package dev.elifian.chaoslib.fabric;

import dev.elifian.chaoslib.common.platform.services.NetworkHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.function.BiConsumer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Consumer;
//#if MC < 1.21.1
import dev.elifian.chaoslib.common.network.ChaosPacket;
import java.util.function.Function;
//#endif
//#if MC >= 1.21.1
//$$ import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
//$$ import net.minecraft.network.codec.StreamCodec;
//$$ import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#else
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.resources.ResourceLocation;
//#endif

public final class FabricNetworkHelper implements NetworkHelper {
    private static final List<PendingReceiver<?>> PENDING_CLIENT_RECEIVERS = new ArrayList<>();

    @Override
    public void activateClientReceivers() {
        List<PendingReceiver<?>> pending = List.copyOf(PENDING_CLIENT_RECEIVERS);
        PENDING_CLIENT_RECEIVERS.clear();
        for (PendingReceiver<?> receiver : pending) ClientReceivers.register(receiver);
    }

    private static LinkedHashSet<ServerPlayer> trackingRecipients(Entity entity) {
        LinkedHashSet<ServerPlayer> recipients = new LinkedHashSet<>(PlayerLookup.tracking(entity));
        if (entity instanceof ServerPlayer player) recipients.add(player);
        return recipients;
    }

    private static final class ClientReceivers {
        private ClientReceivers() {
        }

//#if MC >= 1.21.1
        //$$ private static <T extends CustomPacketPayload> void register(PendingReceiver<T> receiver) {
            //$$ ClientPlayNetworking.registerGlobalReceiver(receiver.type(), (payload, context) -> context.client().execute(() -> receiver.handler().accept(payload)));
        //$$ }
//#else
        private static <T extends ChaosPacket> void register(PendingReceiver<T> receiver) {
            ClientPlayNetworking.registerGlobalReceiver(receiver.id(), (client, listener, buf, responseSender) -> {
                T packet = receiver.decoder().apply(buf);
                client.execute(() -> receiver.handler().accept(packet));
            });
        }
//#endif
    }

//#if MC >= 1.21.1
    //$$ @Override
    //$$ public <T extends CustomPacketPayload> void registerServerbound(CustomPacketPayload.Type<T> type, StreamCodec<FriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler) {
        //$$ PayloadTypeRegistry.playC2S().register(type, codec);
        //$$ ServerPlayNetworking.registerGlobalReceiver(type, (payload, context) -> handler.accept(payload, context.player()));
    //$$ }
//$$
    //$$ @Override
    //$$ public void sendToServer(CustomPacketPayload payload) {
        //$$ if (ClientPlayNetworking.canSend(payload.type())) ClientPlayNetworking.send(payload);
    //$$ }
//$$
    //$$ @Override
    //$$ public <T extends CustomPacketPayload> void registerClientbound(CustomPacketPayload.Type<T> type, StreamCodec<FriendlyByteBuf, T> codec, Consumer<T> handler) {
        //$$ PayloadTypeRegistry.playS2C().register(type, codec);
        //$$ PENDING_CLIENT_RECEIVERS.add(new PendingReceiver<>(type, handler));
    //$$ }
//$$
    //$$ @Override
    //$$ public void sendToTracking(Entity entity, CustomPacketPayload payload) {
        //$$ for (ServerPlayer player : trackingRecipients(entity)) {
            //$$ if (ServerPlayNetworking.canSend(player, payload.type())) ServerPlayNetworking.send(player, payload);
        //$$ }
    //$$ }
//$$
    //$$ @Override
    //$$ public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        //$$ if (ServerPlayNetworking.canSend(player, payload.type())) ServerPlayNetworking.send(player, payload);
    //$$ }
//$$
    //$$ private record PendingReceiver<T extends CustomPacketPayload>(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
    //$$ }
//#else
    @Override
    public <T extends ChaosPacket> void registerServerbound(ResourceLocation id, Function<FriendlyByteBuf, T> decoder, BiConsumer<T, ServerPlayer> handler) {
        ServerPlayNetworking.registerGlobalReceiver(id, (server, player, listener, buf, responseSender) -> {
            T packet = decoder.apply(buf);
            server.execute(() -> handler.accept(packet, player));
        });
    }

    @Override
    public void sendToServer(ChaosPacket packet) {
        if (!ClientPlayNetworking.canSend(packet.id())) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        packet.encode(buf);
        ClientPlayNetworking.send(packet.id(), buf);
    }

    @Override
    public <T extends ChaosPacket> void registerClientbound(ResourceLocation id, Function<FriendlyByteBuf, T> decoder, Consumer<T> handler) {
        PENDING_CLIENT_RECEIVERS.add(new PendingReceiver<>(id, decoder, handler));
    }

    @Override
    public void sendToTracking(Entity entity, ChaosPacket packet) {
        for (ServerPlayer player : trackingRecipients(entity)) {
            if (!ServerPlayNetworking.canSend(player, packet.id())) continue;
            FriendlyByteBuf buf = PacketByteBufs.create();
            packet.encode(buf);
            ServerPlayNetworking.send(player, packet.id(), buf);
        }
    }

    @Override
    public void sendToPlayer(ServerPlayer player, ChaosPacket packet) {
        if (!ServerPlayNetworking.canSend(player, packet.id())) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        packet.encode(buf);
        ServerPlayNetworking.send(player, packet.id(), buf);
    }

    private record PendingReceiver<T extends ChaosPacket>(ResourceLocation id, Function<FriendlyByteBuf, T> decoder, Consumer<T> handler) {
    }
//#endif
}
