package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Height an entity may step onto a part.
 *
 * @param value percentage or voxel count, depending on the mode; ignored by {@link Mode#VANILLA}
 */
@ChaosApi.Since("2.2.0")
public record GeoMultipartStepHeight(Mode mode, double value) {
    private static final double VOXELS_PER_BLOCK = 16.0d;
    private static final GeoMultipartStepHeight VANILLA = new GeoMultipartStepHeight(Mode.VANILLA, 0.0d);

    public GeoMultipartStepHeight {
        if (mode == null) {
            throw new IllegalArgumentException("Multipart step height mode cannot be null");
        }
        if (!Double.isFinite(value) || value < 0.0d) {
            throw new IllegalArgumentException("Multipart step height value must be finite and non-negative");
        }
    }

    public static GeoMultipartStepHeight vanilla() {
        return VANILLA;
    }

    public static GeoMultipartStepHeight hitboxPercent(double percent) {
        return new GeoMultipartStepHeight(Mode.HITBOX_PERCENT, percent);
    }

    public static GeoMultipartStepHeight voxels(double voxels) {
        return new GeoMultipartStepHeight(Mode.VOXELS, voxels);
    }

    public double resolve(double vanillaStepHeight, double hitboxHeight) {
        return switch (this.mode) {
            case VANILLA -> Math.max(0.0d, vanillaStepHeight);
            case HITBOX_PERCENT -> Math.max(0.0d, hitboxHeight) * this.value / 100.0d;
            case VOXELS -> this.value / VOXELS_PER_BLOCK;
        };
    }

    public enum Mode {
        VANILLA,
        HITBOX_PERCENT,
        VOXELS
    }
}
