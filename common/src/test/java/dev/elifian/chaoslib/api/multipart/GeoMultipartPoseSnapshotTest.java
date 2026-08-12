package dev.elifian.chaoslib.api.multipart;

import dev.elifian.chaoslib.network.s2c.GeoMultipartPoseSnapshotS2CPacket;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class GeoMultipartPoseSnapshotTest {
    private static final GeoMultipartPoseSnapshotS2CPacket.Entry ENTRY = new GeoMultipartPoseSnapshotS2CPacket.Entry(
            3, new GeoTrackedBonePose(1.0d, 2.0d, 3.0d, 0.0f, 0.0f, 0.0f, 1.0f)
    );

    @Test
    void headerFields() {
        GeoMultipartPoseSnapshotS2CPacket packet = new GeoMultipartPoseSnapshotS2CPacket(
                17, 991L, 6, 2048L, true, false, List.of()
        );

        assertEquals(17, packet.entityId());
        assertEquals(991L, packet.rigHash());
        assertEquals(6, packet.partCount());
        assertEquals(2048L, packet.serverTick());
        assertTrue(packet.full());
        assertFalse(packet.stopped());
        assertTrue(packet.entries().isEmpty());
    }

    @Test
    void entriesCopied() {
        ArrayList<GeoMultipartPoseSnapshotS2CPacket.Entry> entries = new ArrayList<>(List.of(ENTRY));
        GeoMultipartPoseSnapshotS2CPacket packet = new GeoMultipartPoseSnapshotS2CPacket(
                1, 0L, 1, 0L, true, false, entries
        );
        entries.clear();

        assertEquals(List.of(ENTRY), packet.entries());
        assertThrows(UnsupportedOperationException.class, () -> packet.entries().clear());
    }

    @Test
    void partCountOverLimitRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new GeoMultipartPoseSnapshotS2CPacket(1, 0L, 257, 0L, true, false, List.of()));
    }

    @Test
    void negativePartCountRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new GeoMultipartPoseSnapshotS2CPacket(1, 0L, -1, 0L, true, false, List.of()));
    }

    @Test
    void entriesOverLimitRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new GeoMultipartPoseSnapshotS2CPacket(1, 0L, 256, 0L, true, false, Collections.nCopies(257, ENTRY)));
    }
}
