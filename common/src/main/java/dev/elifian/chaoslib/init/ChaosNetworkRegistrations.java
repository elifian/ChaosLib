package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.network.c2s.GeoMultipartBoneSyncC2SPacket;
import dev.elifian.chaoslib.network.c2s.GeoMultipartMeleeHitHintC2SPacket;
import dev.elifian.chaoslib.network.c2s.GeoMultipartUseHintC2SPacket;
import dev.elifian.chaoslib.platform.Services;
import dev.elifian.chaoslib.client.animation.GeoAnimationClientHandler;
import dev.elifian.chaoslib.network.s2c.GeoAnimationTriggerS2CPacket;

/** Every packet ChaosLib speaks, in one place. */
public final class ChaosNetworkRegistrations {
    private ChaosNetworkRegistrations() {
    }

    public static void register() {
        Services.NETWORK.registerServerbound(
//#if MC >= 1.21.1
                GeoMultipartBoneSyncC2SPacket.TYPE,
                GeoMultipartBoneSyncC2SPacket.STREAM_CODEC,
//#else
                //$$ GeoMultipartBoneSyncC2SPacket.ID,
                //$$ GeoMultipartBoneSyncC2SPacket::decode,
//#endif
                GeoMultipartBoneSyncC2SPacket::handle
        );
        Services.NETWORK.registerServerbound(
//#if MC >= 1.21.1
                GeoMultipartMeleeHitHintC2SPacket.TYPE,
                GeoMultipartMeleeHitHintC2SPacket.STREAM_CODEC,
//#else
                //$$ GeoMultipartMeleeHitHintC2SPacket.ID,
                //$$ GeoMultipartMeleeHitHintC2SPacket::decode,
//#endif
                GeoMultipartMeleeHitHintC2SPacket::handle
        );
        Services.NETWORK.registerServerbound(
//#if MC >= 1.21.1
                GeoMultipartUseHintC2SPacket.TYPE,
                GeoMultipartUseHintC2SPacket.STREAM_CODEC,
//#else
                //$$ GeoMultipartUseHintC2SPacket.ID,
                //$$ GeoMultipartUseHintC2SPacket::decode,
//#endif
                GeoMultipartUseHintC2SPacket::handle
        );
    }

    public static void registerClientbound() {
        Services.NETWORK.registerClientbound(
//#if MC >= 1.21.1
                GeoAnimationTriggerS2CPacket.TYPE,
                GeoAnimationTriggerS2CPacket.STREAM_CODEC,
//#else
                //$$ GeoAnimationTriggerS2CPacket.ID,
                //$$ GeoAnimationTriggerS2CPacket::decode,
//#endif
                GeoAnimationClientHandler::handle
        );
    }
}
