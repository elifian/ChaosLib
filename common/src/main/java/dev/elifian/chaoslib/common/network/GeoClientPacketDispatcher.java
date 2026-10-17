package dev.elifian.chaoslib.common.network;

import dev.elifian.chaoslib.common.network.s2c.GeoAnimationTriggerS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionChunkS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionManifestS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartPoseSnapshotS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoWalkerSnapshotS2CPacket;

import java.util.function.Consumer;

public final class GeoClientPacketDispatcher {
    private static Consumer<GeoMultipartDefinitionManifestS2CPacket> manifestHandler = ignored -> {
    };
    private static Consumer<GeoMultipartDefinitionChunkS2CPacket> chunkHandler = ignored -> {
    };
    private static Consumer<GeoMultipartPoseSnapshotS2CPacket> poseHandler = ignored -> {
    };
    private static Consumer<GeoAnimationTriggerS2CPacket> animationHandler = ignored -> {
    };
    private static Consumer<GeoWalkerSnapshotS2CPacket> walkerHandler = ignored -> {
    };

    private GeoClientPacketDispatcher() {
    }

    public static void bind(
            Consumer<GeoMultipartDefinitionManifestS2CPacket> manifests,
            Consumer<GeoMultipartDefinitionChunkS2CPacket> chunks,
            Consumer<GeoMultipartPoseSnapshotS2CPacket> poses,
            Consumer<GeoAnimationTriggerS2CPacket> animations,
            Consumer<GeoWalkerSnapshotS2CPacket> walkers
    ) {
        manifestHandler = manifests;
        chunkHandler = chunks;
        poseHandler = poses;
        animationHandler = animations;
        walkerHandler = walkers;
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

    public static void handleWalker(GeoWalkerSnapshotS2CPacket packet) {
        walkerHandler.accept(packet);
    }
}
