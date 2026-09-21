package dev.elifian.chaoslib.api.multipart;

import dev.elifian.chaoslib.network.s2c.GeoMultipartPoseSnapshotS2CPacket;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class GeoMultipartPoseSnapshotTest {
    @Test
    void entriesCopied() {
        GeoTrackedBonePose pose = new GeoTrackedBonePose(1.0d, 2.0d, 3.0d, 0.0f, 0.0f, 0.0f, 1.0f);
        ArrayList<GeoMultipartPoseSnapshotS2CPacket.Entry> entries = new ArrayList<>();
        entries.add(new GeoMultipartPoseSnapshotS2CPacket.Entry(3, pose));
        GeoMultipartPoseSnapshotS2CPacket packet = new GeoMultipartPoseSnapshotS2CPacket(17, 991L, 6, 2048L, true, false, entries);
        entries.clear();

        assertEquals(List.of(new GeoMultipartPoseSnapshotS2CPacket.Entry(3, pose)), packet.entries());
        assertThrows(UnsupportedOperationException.class, () -> packet.entries().clear());
    }

    @Test
    void partCountOverLimitRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new GeoMultipartPoseSnapshotS2CPacket(1, 0L, 257, 0L, true, false, List.of()));
    }
}
