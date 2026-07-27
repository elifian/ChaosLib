package dev.elifian.chaoslib.platform.forge.model;

import dev.elifian.chaoslib.model.baked.GeoStaticModelData;
import net.minecraftforge.client.model.data.ModelProperty;

public final class ForgeGeoModelProperties {
    public static final ModelProperty<GeoStaticModelData.State> STATE = new ModelProperty<>();

    private ForgeGeoModelProperties() {
    }
}
