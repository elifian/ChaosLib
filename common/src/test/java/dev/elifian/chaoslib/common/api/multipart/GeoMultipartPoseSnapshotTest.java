package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.network.s2c.GeoMultipartPoseSnapshotS2CPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class GeoMultipartPoseSnapshotTest {
    @Test
    void positionsQuantize() {
        GeoTrackedBonePose pose = roundTrip(new GeoTrackedBonePose(0.3333d, -2.25d, 100.0d, 0.0f, 0.0f, 0.0f, 1.0f)).pose();

        assertEquals(0.333251953125d, pose.x(), 1.0e-12d);
        assertEquals(-2.25d, pose.y(), 1.0e-12d);
        assertEquals(100.0d, pose.z(), 1.0e-12d);
    }

    @Test
    void quaternionsQuantizeAndClamp() {
        GeoTrackedBonePose pose = roundTrip(new GeoTrackedBonePose(0.0d, 0.0d, 0.0d, 0.5f, -1.0f, 2.0f, 0.0f)).pose();

        assertEquals(0.50001526f, pose.qx(), 1.0e-6f);
        assertEquals(-1.0f, pose.qy(), 1.0e-6f);
        assertEquals(1.0f, pose.qz(), 1.0e-6f);
        assertEquals(0.0f, pose.qw(), 1.0e-6f);
    }

    @Test
    void headerRoundTrips() {
        GeoMultipartPoseSnapshotS2CPacket packet = roundTrip(new GeoMultipartPoseSnapshotS2CPacket(17, 991L, 6, 2048L, true, false, List.of()));

        assertEquals(17, packet.entityId());
        assertEquals(991L, packet.rigHash());
        assertEquals(6, packet.partCount());
        assertEquals(2048L, packet.serverTick());
    }

    @Test
    void partCountOverLimitRejected() {
        assertThrows(IllegalArgumentException.class, () -> new GeoMultipartPoseSnapshotS2CPacket(1, 0L, 257, 0L, true, false, List.of()));
    }

    private static GeoMultipartPoseSnapshotS2CPacket.Entry roundTrip(GeoTrackedBonePose pose) {
        return roundTrip(new GeoMultipartPoseSnapshotS2CPacket(1, 0L, 1, 0L, true, false, List.of(new GeoMultipartPoseSnapshotS2CPacket.Entry(3, pose)))).entries().get(0);
    }

//#if MC >= 1.21.1
    //$$ private static GeoMultipartPoseSnapshotS2CPacket roundTrip(GeoMultipartPoseSnapshotS2CPacket packet) {
        //$$ FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        //$$ GeoMultipartPoseSnapshotS2CPacket.STREAM_CODEC.encode(buffer, packet);
        //$$ return GeoMultipartPoseSnapshotS2CPacket.STREAM_CODEC.decode(buffer);
    //$$ }
//#else
    private static GeoMultipartPoseSnapshotS2CPacket roundTrip(GeoMultipartPoseSnapshotS2CPacket packet) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        packet.encode(buffer);
        return GeoMultipartPoseSnapshotS2CPacket.decode(buffer);
    }
//#endif
}
