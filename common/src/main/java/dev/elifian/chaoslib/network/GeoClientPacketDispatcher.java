package dev.elifian.chaoslib.network;

import dev.elifian.chaoslib.network.s2c.GeoAnimationTriggerS2CPacket;
import dev.elifian.chaoslib.network.s2c.GeoMultipartDefinitionChunkS2CPacket;
import dev.elifian.chaoslib.network.s2c.GeoMultipartDefinitionManifestS2CPacket;
import dev.elifian.chaoslib.network.s2c.GeoMultipartPoseSnapshotS2CPacket;

import java.util.function.Consumer;

/** Common-side packet endpoints whose physical-client handlers are installed during client init. */
public final class GeoClientPacketDispatcher {
    private static Consumer<GeoMultipartDefinitionManifestS2CPacket> manifestHandler = ignored -> {
    };
    private static Consumer<GeoMultipartDefinitionChunkS2CPacket> chunkHandler = ignored -> {
    };
    private static Consumer<GeoMultipartPoseSnapshotS2CPacket> poseHandler = ignored -> {
    };
    private static Consumer<GeoAnimationTriggerS2CPacket> animationHandler = ignored -> {
    };

    private GeoClientPacketDispatcher() {
    }

    public static void bind(
            Consumer<GeoMultipartDefinitionManifestS2CPacket> manifests,
            Consumer<GeoMultipartDefinitionChunkS2CPacket> chunks,
            Consumer<GeoMultipartPoseSnapshotS2CPacket> poses,
            Consumer<GeoAnimationTriggerS2CPacket> animations
    ) {
        manifestHandler = manifests;
        chunkHandler = chunks;
        poseHandler = poses;
        animationHandler = animations;
    }

    public static void handleManifest(GeoMultipartDefinitionManifestS2CPacket packet) {
        manifestHandler.accept(packet);
    }

    public static void handleChunk(GeoMultipartDefinitionChunkS2CPacket packet) {
        chunkHandler.accept(packet);
    }

    public static void handlePose(GeoMultipartPoseSnapshotS2CPacket packet) {
        poseHandler.accept(packet);
    }

    public static void handleAnimation(GeoAnimationTriggerS2CPacket packet) {
        animationHandler.accept(packet);
    }
}
