package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.api.animation.AnimationPlaybackController;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class GpuProceduralPoseLayerTest {
    @Test
    void newLayerEmpty() {
        assertTrue(new GpuProceduralPoseLayer().isEmpty());
    }

    @Test
    void posedBoneNotEmpty() {
        GpuProceduralPoseLayer layer = new GpuProceduralPoseLayer();
        layer.bone("head").position(1.0f, 2.0f, 3.0f);

        assertFalse(layer.isEmpty());
        assertEquals(2.0f, layer.bone("head").posY());
    }

    @Test
    void zeroWeightEmpty() {
        GpuProceduralPoseLayer layer = new GpuProceduralPoseLayer();
        layer.bone("leg").position(1.0f, 1.0f, 1.0f);
        layer.setWeight(0.0f);

        assertTrue(layer.isEmpty());
    }

    @Test
    void negativeWeightClamped() {
        GpuProceduralPoseLayer layer = new GpuProceduralPoseLayer();
        layer.setWeight(-2.0f);

        assertEquals(0.0f, layer.weight());
    }

    @Test
    void nullBlendIsAdditive() {
        GpuProceduralPoseLayer layer = new GpuProceduralPoseLayer();
        layer.setBlendMode(AnimationPlaybackController.BlendMode.OVERRIDE);
        layer.setBlendMode(null);

        assertEquals(AnimationPlaybackController.BlendMode.ADDITIVE, layer.blendMode());
    }

    @Test
    void resetClearsPose() {
        GpuProceduralPoseLayer layer = new GpuProceduralPoseLayer();
        layer.setWeight(0.5f);
        layer.setBlendMode(AnimationPlaybackController.BlendMode.OVERRIDE);
        GpuProceduralPoseLayer.BonePose pose = layer.bone("arm");
        pose.position(5.0f, 6.0f, 7.0f);
        pose.rotation(0.1f, 0.2f, 0.3f);
        pose.scale(2.0f, 3.0f, 4.0f);

        layer.reset();

        assertTrue(layer.isEmpty());
        assertEquals(0.0f, pose.posX());
        assertEquals(0.0f, pose.rotZ());
        assertEquals(1.0f, pose.scaleY());
        assertEquals(1.0f, layer.weight());
        assertEquals(AnimationPlaybackController.BlendMode.ADDITIVE, layer.blendMode());
    }
}
