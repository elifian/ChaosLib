package dev.elifian.chaoslib.client.model.baked;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;

@OnlyIn(Dist.CLIENT)
public final class StaticGeoGeometryLoader implements IGeometryLoader<StaticGeoGeometry> {
    public static final StaticGeoGeometryLoader INSTANCE = new StaticGeoGeometryLoader();

    private StaticGeoGeometryLoader() {
    }

    @Override
    public StaticGeoGeometry read(JsonObject jsonObject, JsonDeserializationContext deserializationContext) {
        return new StaticGeoGeometry();
    }
}
