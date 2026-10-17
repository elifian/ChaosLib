package dev.elifian.chaoslib.common.init;

import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.common.network.GeoClientPacketDispatcher;
import dev.elifian.chaoslib.common.network.s2c.ChaosTickSyncS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoAnimationTriggerS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartPoseSnapshotS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionManifestS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionChunkS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoWalkerSnapshotS2CPacket;
import dev.elifian.chaoslib.common.network.c2s.GeoMultipartDefinitionRequestC2SPacket;
import dev.elifian.chaoslib.common.multipart.registry.GeoMultipartDefinitionServerSync;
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
        Services.NETWORK.registerServerbound(
//#if MC >= 1.21.1
                GeoMultipartDefinitionRequestC2SPacket.TYPE,
                GeoMultipartDefinitionRequestC2SPacket.STREAM_CODEC,
//#else
                //$$ GeoMultipartDefinitionRequestC2SPacket.ID,
                //$$ GeoMultipartDefinitionRequestC2SPacket::decode,
//#endif
                GeoMultipartDefinitionServerSync::handleRequest
        );
    }

    public static void registerClientbound() {
        Services.NETWORK.registerClientbound(
//#if MC >= 1.21.1
                GeoMultipartDefinitionManifestS2CPacket.TYPE,
                GeoMultipartDefinitionManifestS2CPacket.STREAM_CODEC,
//#else
                //$$ GeoMultipartDefinitionManifestS2CPacket.ID,
                //$$ GeoMultipartDefinitionManifestS2CPacket::decode,
//#endif
                GeoClientPacketDispatcher::handleManifest
        );
        Services.NETWORK.registerClientbound(
//#if MC >= 1.21.1
                GeoMultipartDefinitionChunkS2CPacket.TYPE,
                GeoMultipartDefinitionChunkS2CPacket.STREAM_CODEC,
//#else
                //$$ GeoMultipartDefinitionChunkS2CPacket.ID,
                //$$ GeoMultipartDefinitionChunkS2CPacket::decode,
//#endif
                GeoClientPacketDispatcher::handleChunk
        );
        Services.NETWORK.registerClientbound(
//#if MC >= 1.21.1
                GeoMultipartPoseSnapshotS2CPacket.TYPE,
                GeoMultipartPoseSnapshotS2CPacket.STREAM_CODEC,
//#else
                //$$ GeoMultipartPoseSnapshotS2CPacket.ID,
                //$$ GeoMultipartPoseSnapshotS2CPacket::decode,
//#endif
                GeoClientPacketDispatcher::handlePose
        );
        Services.NETWORK.registerClientbound(
//#if MC >= 1.21.1
                GeoAnimationTriggerS2CPacket.TYPE,
                GeoAnimationTriggerS2CPacket.STREAM_CODEC,
//#else
                //$$ GeoAnimationTriggerS2CPacket.ID,
                //$$ GeoAnimationTriggerS2CPacket::decode,
//#endif
                GeoClientPacketDispatcher::handleAnimation
        );
        Services.NETWORK.registerClientbound(
//#if MC >= 1.21.1
                GeoWalkerSnapshotS2CPacket.TYPE,
                GeoWalkerSnapshotS2CPacket.STREAM_CODEC,
//#else
                //$$ GeoWalkerSnapshotS2CPacket.ID,
                //$$ GeoWalkerSnapshotS2CPacket::decode,
//#endif
                GeoClientPacketDispatcher::handleWalker
        );
        Services.NETWORK.registerClientbound(
//#if MC >= 1.21.1
                ChaosTickSyncS2CPacket.TYPE,
                ChaosTickSyncS2CPacket.STREAM_CODEC,
//#else
                //$$ ChaosTickSyncS2CPacket.ID,
                //$$ ChaosTickSyncS2CPacket::decode,
//#endif
                packet -> ChaosClientTicks.receive(packet.serverTick())
        );
    }

    private static void syncTick(MinecraftServer server, long tick) {
        if (tick % TICK_SYNC_INTERVAL != 0) {
            return;
        }
        ChaosTickSyncS2CPacket packet = new ChaosTickSyncS2CPacket(tick);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Services.NETWORK.sendToPlayer(player, packet);
        }
    }
}
