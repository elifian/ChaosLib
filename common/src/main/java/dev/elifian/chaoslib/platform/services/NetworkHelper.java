package dev.elifian.chaoslib.platform.services;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;

/**
 * Packet transport. The payloads are vanilla {@link CustomPacketPayload}s; only registering and
 * sending them differs between loaders. Handlers are always called on the server thread.
 */
public interface NetworkHelper {
    <T extends CustomPacketPayload> void registerServerbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<FriendlyByteBuf, T> codec,
            BiConsumer<T, ServerPlayer> handler);

    void sendToServer(CustomPacketPayload payload);

    <T extends CustomPacketPayload> void registerClientbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<FriendlyByteBuf, T> codec,
            Consumer<T> handler);

    void sendToTracking(Entity entity, CustomPacketPayload payload);
}
