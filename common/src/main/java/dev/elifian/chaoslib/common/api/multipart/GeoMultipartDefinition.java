package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Immutable, renderer-independent description of a multipart collision rig. */
@ChaosApi.Since("2.2.0")
public record GeoMultipartDefinition(ResourceLocation id, int revision, List<Part> parts) {
    public GeoMultipartDefinition {
        if (id == null) {
            throw new IllegalArgumentException("Multipart definition id cannot be null");
        }
        if (revision < 0) {
            throw new IllegalArgumentException("Multipart definition revision cannot be negative");
        }
        parts = List.copyOf(parts);
    }

    public record Part(
            String boneName,
            float width,
            float height,
            float depth,
            float offsetX,
            float offsetY,
            float offsetZ,
            float qx,
            float qy,
            float qz,
            float qw,
            List<GeoMultipartLocalBox> boxes
    ) {
        public Part {
            if (boneName == null || boneName.isBlank()) {
                throw new IllegalArgumentException("Multipart bone name cannot be blank");
            }
            boxes = List.copyOf(boxes);
        }

        public boolean composite() {
            return !this.boxes.isEmpty();
        }
    }
}
