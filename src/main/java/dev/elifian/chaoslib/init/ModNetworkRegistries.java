package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.network.c2s.GeoMultipartBoneSyncC2SPacket;
import dev.elifian.chaoslib.network.c2s.GeoMultipartMeleeHitHintC2SPacket;
import dev.elifian.chaoslib.network.c2s.GeoMultipartUseHintC2SPacket;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetworkRegistries {
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ChaosLib.id("main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );
    private static boolean registered;

    private ModNetworkRegistries() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        int id = 0;
        CHANNEL.registerMessage(
                id++,
                GeoMultipartBoneSyncC2SPacket.class,
                GeoMultipartBoneSyncC2SPacket::encode,
                GeoMultipartBoneSyncC2SPacket::decode,
                GeoMultipartBoneSyncC2SPacket::handle
        );
        CHANNEL.registerMessage(
                id++,
                GeoMultipartMeleeHitHintC2SPacket.class,
                GeoMultipartMeleeHitHintC2SPacket::encode,
                GeoMultipartMeleeHitHintC2SPacket::decode,
                GeoMultipartMeleeHitHintC2SPacket::handle
        );
        CHANNEL.registerMessage(
                id++,
                GeoMultipartUseHintC2SPacket.class,
                GeoMultipartUseHintC2SPacket::encode,
                GeoMultipartUseHintC2SPacket::decode,
                GeoMultipartUseHintC2SPacket::handle
        );
    }
}
