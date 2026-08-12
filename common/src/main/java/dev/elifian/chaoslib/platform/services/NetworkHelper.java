package dev.elifian.chaoslib.platform.services;

//#if MC >= 1.21.1
import net.minecraft.network.codec.StreamCodec;
//#else
//$$ import dev.elifian.chaoslib.network.ChaosPacket;
//#endif
import net.minecraft.network.FriendlyByteBuf;
//#if MC >= 1.21.1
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
import net.minecraft.world.entity.Entity;

/** Packet transport. */
public interface NetworkHelper {
//#if MC >= 1.21.1
    <T extends CustomPacketPayload> void registerServerbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<FriendlyByteBuf, T> codec,
//#else
    //$$ <T extends ChaosPacket> void registerServerbound(
            //$$ ResourceLocation id,
            //$$ Function<FriendlyByteBuf, T> decoder,
//#endif
            BiConsumer<T, ServerPlayer> handler);

//#if MC >= 1.21.1
    void sendToServer(CustomPacketPayload payload);
//#else
    //$$ void sendToServer(ChaosPacket packet);
//#endif

//#if MC >= 1.21.1
    <T extends CustomPacketPayload> void registerClientbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<FriendlyByteBuf, T> codec,
//#else
    //$$ <T extends ChaosPacket> void registerClientbound(
            //$$ ResourceLocation id,
            //$$ Function<FriendlyByteBuf, T> decoder,
//#endif
            Consumer<T> handler);

//#if MC >= 1.21.1
    void sendToTracking(Entity entity, CustomPacketPayload payload);
//#else
    //$$ void sendToTracking(Entity entity, ChaosPacket packet);
//#endif

//#if MC >= 1.21.1
    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);
//#else
    //$$ void sendToPlayer(ServerPlayer player, ChaosPacket packet);
//#endif

    /** Activates physical-client receivers after common packet codecs have been registered. */
    default void activateClientReceivers() {
    }
}
