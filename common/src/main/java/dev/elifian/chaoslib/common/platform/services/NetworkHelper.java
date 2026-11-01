package dev.elifian.chaoslib.common.platform.services;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
//#if MC < 1.21.1
import java.util.function.Function;
//#endif
//#if MC >= 1.21.1
//$$ import net.minecraft.network.codec.StreamCodec;
//$$ import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#else
import dev.elifian.chaoslib.common.network.ChaosPacket;
import net.minecraft.resources.ResourceLocation;
//#endif

public interface NetworkHelper {

    default void activateClientReceivers() {
    }

//#if MC >= 1.21.1
    //$$ <T extends CustomPacketPayload> void registerServerbound(CustomPacketPayload.Type<T> type, StreamCodec<FriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler);
//$$
    //$$ void sendToServer(CustomPacketPayload payload);
//$$
    //$$ <T extends CustomPacketPayload> void registerClientbound(CustomPacketPayload.Type<T> type, StreamCodec<FriendlyByteBuf, T> codec, Consumer<T> handler);
//$$
    //$$ void sendToTracking(Entity entity, CustomPacketPayload payload);
//$$
    //$$ void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);
//#else
    <T extends ChaosPacket> void registerServerbound(ResourceLocation id, Function<FriendlyByteBuf, T> decoder, BiConsumer<T, ServerPlayer> handler);

    void sendToServer(ChaosPacket packet);

    <T extends ChaosPacket> void registerClientbound(ResourceLocation id, Function<FriendlyByteBuf, T> decoder, Consumer<T> handler);

    void sendToTracking(Entity entity, ChaosPacket packet);

    void sendToPlayer(ServerPlayer player, ChaosPacket packet);
//#endif
}
