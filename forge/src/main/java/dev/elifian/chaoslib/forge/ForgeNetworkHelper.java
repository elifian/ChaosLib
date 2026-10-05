package dev.elifian.chaoslib.forge;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.network.ChaosPacket;
import dev.elifian.chaoslib.common.platform.services.NetworkHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.server.level.ServerLevel;

public final class ForgeNetworkHelper implements NetworkHelper {
    private static final String PROTOCOL_VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ChaosLib.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION),
            NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION));

    private static final Map<ResourceLocation, Function<FriendlyByteBuf, ? extends ChaosPacket>> DECODERS =
            new HashMap<>();
    private static final Map<ResourceLocation, BiConsumer<ChaosPacket, ServerPlayer>> HANDLERS =
            new HashMap<>();
    private static final Map<ResourceLocation, Consumer<ChaosPacket>> CLIENT_HANDLERS = new HashMap<>();
    private static boolean channelRegistered;

    public static void bind(IEventBus modEventBus) {
        ensureChannel();
    }

    private static synchronized void ensureChannel() {
        if (channelRegistered) {
            return;
        }
        channelRegistered = true;
        CHANNEL.registerMessage(0, Envelope.class, Envelope::encode, Envelope::decode,
                ForgeNetworkHelper::receive);
    }

    @Override
    public <T extends ChaosPacket> void registerServerbound(
            ResourceLocation id, Function<FriendlyByteBuf, T> decoder, BiConsumer<T, ServerPlayer> handler) {
        ensureChannel();
        DECODERS.put(id, decoder);
        @SuppressWarnings("unchecked")
        BiConsumer<ChaosPacket, ServerPlayer> erased = (BiConsumer<ChaosPacket, ServerPlayer>) handler;
        HANDLERS.put(id, erased);
    }

    @Override
    public void sendToServer(ChaosPacket packet) {
        ensureChannel();
        ClientPacketListener listener = Minecraft.getInstance().getConnection();
        if (listener != null && CHANNEL.isRemotePresent(listener.getConnection())) {
            CHANNEL.sendToServer(new Envelope(packet));
        }
    }

    @Override
    public <T extends ChaosPacket> void registerClientbound(
            ResourceLocation id,
            Function<FriendlyByteBuf, T> decoder,
            Consumer<T> handler) {
        ensureChannel();
        DECODERS.put(id, decoder);
        @SuppressWarnings("unchecked")
        Consumer<ChaosPacket> erased = (Consumer<ChaosPacket>) handler;
        CLIENT_HANDLERS.put(id, erased);
    }

    @Override
    public void sendToTracking(Entity entity, ChaosPacket packet) {
        ensureChannel();
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        double range = entity.getType().clientTrackingRange() * 16.0d;
        double rangeSquared = range * range;
        for (ServerPlayer player : level.players()) {
            if ((player == entity || player.distanceToSqr(entity) <= rangeSquared)
                    && CHANNEL.isRemotePresent(player.connection.connection)) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Envelope(packet));
            }
        }
    }

    @Override
    public void sendToPlayer(ServerPlayer player, ChaosPacket packet) {
        ensureChannel();
        if (CHANNEL.isRemotePresent(player.connection.connection)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Envelope(packet));
        }
    }

    private static void receive(Envelope envelope, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isClient()) {
                Consumer<ChaosPacket> handler = CLIENT_HANDLERS.get(envelope.packet().id());
                if (handler != null) {
                    handler.accept(envelope.packet());
                }
                return;
            }
            ServerPlayer sender = context.getSender();
            BiConsumer<ChaosPacket, ServerPlayer> handler = HANDLERS.get(envelope.packet().id());
            if (sender != null && handler != null) {
                handler.accept(envelope.packet(), sender);
            }
        });
        context.setPacketHandled(true);
    }

    private record Envelope(ChaosPacket packet) {
        void encode(FriendlyByteBuf buf) {
            buf.writeResourceLocation(packet.id());
            packet.encode(buf);
        }

        static Envelope decode(FriendlyByteBuf buf) {
            ResourceLocation id = buf.readResourceLocation();
            Function<FriendlyByteBuf, ? extends ChaosPacket> decoder = DECODERS.get(id);
            if (decoder == null) {
                throw new IllegalStateException("Unknown ChaosLib packet id " + id);
            }
            return new Envelope(decoder.apply(buf));
        }
    }
}
