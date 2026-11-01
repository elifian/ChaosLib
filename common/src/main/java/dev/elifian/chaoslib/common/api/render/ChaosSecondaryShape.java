package dev.elifian.chaoslib.common.api.render;

import dev.elifian.chaoslib.common.api.ChaosApi;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3fc;

/**
 * The part of a secondary region window that shows the second world; the rest keeps the main world. The shape lives
 * on a flat surface with coordinates (u, v) in 0..1.
 *
 * @param screenToSurface maps (x, y, 1), x and y the normalized device coordinates of the main view, to homogeneous
 *                        (u, v, 1) surface coordinates; divide by the third component
 * @param isOval          the ellipse inscribed in the unit square instead of the whole square
 * @param mask            optional texture with the top row at v = 1, kept where its red channel is at least one half
 * @param flipsMask       reads the mask mirrored along u
 */
@ChaosApi.Since("2.2.0")
public record ChaosSecondaryShape(Matrix3fc screenToSurface, boolean isOval, @Nullable ResourceLocation mask, boolean flipsMask) {
    public ChaosSecondaryShape {
        Objects.requireNonNull(screenToSurface, "screenToSurface");
    }
}
