package dev.elifian.chaoslib.common.api.render;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;

/**
 * Tells ChaosLib that blocks stored in some sections are drawn somewhere else, as with physics sub-levels that
 * keep their blocks in a far-away storage area. Retained blocks, their targeting and outlines in such sections
 * follow the space's transform. Register with {@link ChaosRenderSpaces#register}.
 */
@ChaosApi.Since("2.2.0")
public interface ChaosRenderSpaceProvider {
    /**
     * Key of the space that draws the section, or null when the section renders where it is stored. Keys are
     * compared by identity and must stay the same object for as long as the space exists.
     */
    @Nullable
    Object spaceAt(Level level, int sectionX, int sectionY, int sectionZ);

    /**
     * Writes the transform from stored block coordinates to world coordinates for this frame. Return false to keep
     * the previous transform.
     */
    boolean storageToWorld(Object space, float partialTick, Matrix4d target);
}
