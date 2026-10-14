package dev.elifian.chaoslib.common.init;

import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.common.network.GeoClientPacketDispatcher;
import dev.elifian.chaoslib.common.network.s2c.ChaosTickSyncS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoAnimationTriggerS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartPoseSnapshotS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionManifestS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionChunkS2CPacket;
import dev.elifian.chaoslib.common.network.c2s.GeoMultipartDefinitionRequestC2SPacket;
import dev.elifian.chaoslib.common.multipart.registry.GeoMultipartDefinitionServerSync;
import dev.elifian.chaoslib.common.tick.ChaosClientTicks;

public final class ChaosNetworkRegistrations {
    private ChaosNetworkRegistrations() {
    }

    public static void register() {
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
                ChaosTickSyncS2CPacket.TYPE,
                ChaosTickSyncS2CPacket.STREAM_CODEC,
//#else
                //$$ ChaosTickSyncS2CPacket.ID,
                //$$ ChaosTickSyncS2CPacket::decode,
//#endif
                packet -> ChaosClientTicks.receive(packet.serverTick())
        );
    }
}
