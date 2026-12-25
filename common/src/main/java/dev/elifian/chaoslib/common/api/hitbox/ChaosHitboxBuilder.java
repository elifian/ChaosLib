package dev.elifian.chaoslib.common.api.hitbox;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;
import org.joml.Quaternionfc;

/**
 * Collects the parts a {@link ChaosHitboxProvider} writes. Coordinates are pixels (1/16 block) in the owner frame:
 * for a block the cell's minimum corner, like {@code Block.box}; for an entity its feet position turned by the body
 * yaw (view yaw for non-living entities), +Z pointing forward, +Y up.
 */
@ChaosApi.Since("3.1.0")
public interface ChaosHitboxBuilder {
    /**
     * Level game time in ticks plus the partial tick of the query. Both sides read the same value for the same tick,
     * and it stops while the game is paused or the tick rate is frozen.
     */
    double time();

    /** Adds a box spanning min to max in the owner frame. */
    Box box(String name, double minX, double minY, double minZ, double maxX, double maxY, double maxZ);

    /**
     * Poses a geo model for {@link #bone} at the given clip time; the model origin sits at the owner frame's origin
     * moved by modelToOwner (in blocks). Loaded headless, so it works on the dedicated server.
     */
    ChaosHitboxBuilder model(ResourceLocation model, @Nullable ResourceLocation animation, @Nullable String clip, double seconds, Matrix4fc modelToOwner);

    /** {@link #model} of the owner block's retained appearance (its own {@code ChaosRetainedBlock} or one registered through {@code ChaosRetainedBlocks}), placed and animated like it is drawn. */
    ChaosHitboxBuilder retained();

    /** Adds a box enclosing the cubes of the bone in the pose set by {@link #model} or {@link #retained}. */
    Box bone(String name, String bone);

    /** {@link #bone(String, String)} named after the bone. */
    default Box bone(String bone) {
        return this.bone(bone, bone);
    }

    /** Placement of one part. Transforms apply in call order, in the frame the box was declared in. */
    interface Box {
        /** Point the next {@link #rotate} turns around, in pixels of the frame the box was declared in. */
        Box pivot(double x, double y, double z);

        /** Turns around the pivot by X, then Y, then Z degrees, like a Blockbench bone. */
        Box rotate(float xDegrees, float yDegrees, float zDegrees);

        Box rotate(Quaternionfc rotation);

        /** Moves the box, in pixels. */
        Box offset(double x, double y, double z);

        /** Queries the part answers; all roles when never called. */
        Box roles(ChaosHitboxRole role, ChaosHitboxRole... more);

        /** Damage multiplier of hits on the part, 1 by default. */
        Box damage(float factor);
    }
}
