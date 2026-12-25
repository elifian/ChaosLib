//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * A linked program object shared by every pipeline built from the same cache key, so a plan rebuilt with unchanged
 * sources draws the object the previous plan already drew and the driver has finished. Block bindings and uniform
 * locations belong to the object, so pipelines sharing it see one state. Render thread only.
 */
final class ChaosGlProgram {
    static final int UNRESOLVED_LOCATION = Integer.MIN_VALUE;

    final int id;
    /** Key the program cache shares it under; null for a program nobody else gets. */
    final @Nullable String key;
    /** Mode of a draw the program accepts: patches with tessellation, a geometry shader's input, else triangles. */
    final int firstDrawMode;
    final Map<String, Integer> uniformBlockBindings = new HashMap<>();
    final Object2IntOpenHashMap<String> uniformLocations = new Object2IntOpenHashMap<>();
    /** NVIDIA finishes a program loaded from a binary inside its first draw, 100 ms for a large one. */
    boolean needsFirstDraw;
    /** Pipelines that use it; the cache deletes it when the last one closes. */
    int users = 1;

    ChaosGlProgram(int id, @Nullable String key, int firstDrawMode, boolean needsFirstDraw) {
        this.id = id;
        this.key = key;
        this.firstDrawMode = firstDrawMode;
        this.needsFirstDraw = needsFirstDraw;
        this.uniformLocations.defaultReturnValue(UNRESOLVED_LOCATION);
    }
}
