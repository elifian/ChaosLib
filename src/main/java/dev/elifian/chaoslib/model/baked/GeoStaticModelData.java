package dev.elifian.chaoslib.model.baked;

import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

public final class GeoStaticModelData {
    public static final ModelProperty<State> STATE = new ModelProperty<>();

    private GeoStaticModelData() {
    }

    public record State(@Nullable StaticGeoRenderMode renderMode, @Nullable String variantKey) {
        public boolean isEmpty() {
            return this.renderMode == null && this.variantKey == null;
        }
    }
}
