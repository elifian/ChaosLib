package dev.elifian.chaoslib.common.init;

import dev.elifian.chaoslib.common.multipart.registry.GeoMultipartDefinitionServerSync;
import dev.elifian.chaoslib.common.network.GeoClientPacketDispatcher;
import dev.elifian.chaoslib.common.network.c2s.GeoMultipartDefinitionRequestC2SPacket;
import dev.elifian.chaoslib.common.network.s2c.ChaosTickSyncS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoAnimationTriggerS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionChunkS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionManifestS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartPoseSnapshotS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoWalkerSnapshotS2CPacket;
import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.common.tick.ChaosClientTicks;
import dev.elifian.chaoslib.common.tick.ChaosServerTicks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class ChaosNetworkRegistrations {
    private static final int TICK_SYNC_INTERVAL = 2;

    private ChaosNetworkRegistrations() {
    }

    public static void register() {
        ChaosServerTicks.onTick(ChaosNetworkRegistrations::syncTick);
//#if MC >= 1.21.1
        //$$ Services.NETWORK.registerServerbound(GeoMultipartDefinitionRequestC2SPacket.TYPE, GeoMultipartDefinitionRequestC2SPacket.STREAM_CODEC, GeoMultipartDefinitionServerSync::handleRequest);
//#else
        Services.NETWORK.registerServerbound(GeoMultipartDefinitionRequestC2SPacket.ID, GeoMultipartDefinitionRequestC2SPacket::decode, GeoMultipartDefinitionServerSync::handleRequest);
//#endif
    }

    private static void syncTick(MinecraftServer server, long tick) {
        if (tick % TICK_SYNC_INTERVAL != 0) return;
        ChaosTickSyncS2CPacket packet = new ChaosTickSyncS2CPacket(tick);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) Services.NETWORK.sendToPlayer(player, packet);
    }

//#if MC >= 1.21.1
    //$$ public static void registerClientbound() {
        //$$ Services.NETWORK.registerClientbound(GeoMultipartDefinitionManifestS2CPacket.TYPE, GeoMultipartDefinitionManifestS2CPacket.STREAM_CODEC, GeoClientPacketDispatcher::handleManifest);
        //$$ Services.NETWORK.registerClientbound(GeoMultipartDefinitionChunkS2CPacket.TYPE, GeoMultipartDefinitionChunkS2CPacket.STREAM_CODEC, GeoClientPacketDispatcher::handleChunk);
        //$$ Services.NETWORK.registerClientbound(GeoMultipartPoseSnapshotS2CPacket.TYPE, GeoMultipartPoseSnapshotS2CPacket.STREAM_CODEC, GeoClientPacketDispatcher::handlePose);
        //$$ Services.NETWORK.registerClientbound(GeoAnimationTriggerS2CPacket.TYPE, GeoAnimationTriggerS2CPacket.STREAM_CODEC, GeoClientPacketDispatcher::handleAnimation);
        //$$ Services.NETWORK.registerClientbound(GeoWalkerSnapshotS2CPacket.TYPE, GeoWalkerSnapshotS2CPacket.STREAM_CODEC, GeoClientPacketDispatcher::handleWalker);
        //$$ Services.NETWORK.registerClientbound(ChaosTickSyncS2CPacket.TYPE, ChaosTickSyncS2CPacket.STREAM_CODEC,
                //$$ packet -> ChaosClientTicks.receive(packet.serverTick()));
    //$$ }
//#else
    public static void registerClientbound() {
        Services.NETWORK.registerClientbound(GeoMultipartDefinitionManifestS2CPacket.ID, GeoMultipartDefinitionManifestS2CPacket::decode, GeoClientPacketDispatcher::handleManifest);
        Services.NETWORK.registerClientbound(GeoMultipartDefinitionChunkS2CPacket.ID, GeoMultipartDefinitionChunkS2CPacket::decode, GeoClientPacketDispatcher::handleChunk);
        Services.NETWORK.registerClientbound(GeoMultipartPoseSnapshotS2CPacket.ID, GeoMultipartPoseSnapshotS2CPacket::decode, GeoClientPacketDispatcher::handlePose);
        Services.NETWORK.registerClientbound(GeoAnimationTriggerS2CPacket.ID, GeoAnimationTriggerS2CPacket::decode, GeoClientPacketDispatcher::handleAnimation);
        Services.NETWORK.registerClientbound(GeoWalkerSnapshotS2CPacket.ID, GeoWalkerSnapshotS2CPacket::decode, GeoClientPacketDispatcher::handleWalker);
        Services.NETWORK.registerClientbound(ChaosTickSyncS2CPacket.ID, ChaosTickSyncS2CPacket::decode, packet -> ChaosClientTicks.receive(packet.serverTick()));
    }
//#endif
}
