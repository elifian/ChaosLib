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
import net.minecraft.world.entity.Entity;

public final class FabricNetworkHelper implements NetworkHelper {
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
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) ->
                context.client().execute(() -> handler.accept(payload)));
//#else
        //$$ ClientPlayNetworking.registerGlobalReceiver(id, (client, listener, buf, responseSender) -> {
            //$$ T packet = decoder.apply(buf);
            //$$ client.execute(() -> handler.accept(packet));
        //$$ });
//#endif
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
}
