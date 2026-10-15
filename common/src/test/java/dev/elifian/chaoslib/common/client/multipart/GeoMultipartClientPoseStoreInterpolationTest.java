package dev.elifian.chaoslib.common.client.multipart;

import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class GeoMultipartClientPoseStoreInterpolationTest {
    @Test
    void blendsServerFrames() {
        GeoMultipartClientPoseStore.EntityPoseFrame frame = new GeoMultipartClientPoseStore.EntityPoseFrame();
        frame.receiveAuthoritative(5, 10L, Map.of("root", pose(0)));
        frame.receiveAuthoritative(5, 12L, Map.of("root", pose(8)));
        frame.sample(5, 13.0d, 2.0d);

        assertEquals(4.0d, frame.snapshot().getCurrentPoseOrNull("root").x(), 1.0e-6d);
    }

    @Test
    void extrapolatesPastNewest() {
        assertEquals(1.5d, extrapolatedX(13.5d), 1.0e-6d);
    }

    @Test
    void extrapolationCapped() {
        assertEquals(2.0d, extrapolatedX(30.0d), 1.0e-6d);
    }

    @Test
    void holdsSingleFrame() {
        GeoMultipartClientPoseStore.EntityPoseFrame frame = new GeoMultipartClientPoseStore.EntityPoseFrame();
        frame.receiveAuthoritative(5, 10L, Map.of("root", pose(7)));
        frame.sample(5, 20.0d, 2.0d);

        assertEquals(7.0d, frame.snapshot().getCurrentPoseOrNull("root").x(), 1.0e-6d);
    }

    @Test
    void predictedFrameCurrent() {
        GeoMultipartClientPoseStore.EntityPoseFrame frame = new GeoMultipartClientPoseStore.EntityPoseFrame();

        assertFalse(frame.isCurrent(40, 900L));
        frame.update(40, 900L, Map.of("root", pose(7)), false);
        assertTrue(frame.isCurrent(40, 900L));
        assertFalse(frame.isCurrent(41, 900L));
        assertFalse(frame.isCurrent(40, 901L));
    }

    @Test
    void updateShiftsPrevious() {
        GeoMultipartClientPoseStore.EntityPoseFrame frame = new GeoMultipartClientPoseStore.EntityPoseFrame();
        frame.update(1, 10L, Map.of("root", pose(1)), false);
        frame.update(2, 11L, Map.of("root", pose(2)), false);
        frame.update(3, 12L, Map.of("root", pose(3)), false);

        assertEquals(2.0d, frame.snapshot().getPreviousPoseOrNull("root").x(), 1.0e-6d);
        assertEquals(3.0d, frame.snapshot().getCurrentPoseOrNull("root").x(), 1.0e-6d);
        assertEquals(2.5d, frame.snapshot().getPoseOrNull("root", 0.5f).x(), 1.0e-6d);
    }

    private static double extrapolatedX(double clockTick) {
        GeoMultipartClientPoseStore.EntityPoseFrame frame = new GeoMultipartClientPoseStore.EntityPoseFrame();
        frame.receiveAuthoritative(5, 10L, Map.of("root", pose(0)));
        frame.receiveAuthoritative(5, 11L, Map.of("root", pose(1)));
        frame.sample(5, clockTick, 2.0d);
        return frame.snapshot().getCurrentPoseOrNull("root").x();
    }

    private static GeoTrackedBonePose pose(int x) {
        return new GeoTrackedBonePose(x, 0.0d, 0.0d, 0.0f, 0.0f, 0.0f, 1.0f);
    }
}
