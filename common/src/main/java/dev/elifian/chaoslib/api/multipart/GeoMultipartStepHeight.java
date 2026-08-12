package dev.elifian.chaoslib.api.multipart;

/**
 * Configures how high an entity may step onto a multipart hitbox.
 *
 * @param mode unit used by {@code value}
 * @param value percentage or voxel count; ignored by {@link Mode#VANILLA}
 */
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

    /** Uses the entity's normal vanilla step height. */
    public static GeoMultipartStepHeight vanilla() {
        return VANILLA;
    }

    /** Uses a percentage of the stepping entity's current collision-box height. */
    public static GeoMultipartStepHeight hitboxPercent(double percent) {
        return new GeoMultipartStepHeight(Mode.HITBOX_PERCENT, percent);
    }

    /** Uses an exact number of Minecraft model voxels, where 16 voxels equal one block. */
    public static GeoMultipartStepHeight voxels(double voxels) {
        return new GeoMultipartStepHeight(Mode.VOXELS, voxels);
    }

    /** Resolves this setting into world blocks. */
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
