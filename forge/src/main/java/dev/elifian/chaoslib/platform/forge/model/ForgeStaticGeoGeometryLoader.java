package dev.elifian.chaoslib.platform.forge.model;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;

import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraftforge.client.model.geometry.IGeometryLoader;

@ClientOnly
public final class ForgeStaticGeoGeometryLoader implements IGeometryLoader<ForgeStaticGeoGeometry> {
    public static final ForgeStaticGeoGeometryLoader INSTANCE = new ForgeStaticGeoGeometryLoader();

    private ForgeStaticGeoGeometryLoader() {
    }

    @Override
    public ForgeStaticGeoGeometry read(JsonObject jsonObject, JsonDeserializationContext deserializationContext) {
        return new ForgeStaticGeoGeometry();
    }
}
