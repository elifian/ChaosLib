package dev.elifian.chaoslib.model.baked;

import dev.elifian.chaoslib.api.model.GeoModel;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.util.Identifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.LinkedHashMap;
import java.util.Map;

@OnlyIn(Dist.CLIENT)
public final class StaticGeoModelRegistry {
    private static final Map<Identifier, Entry> ENTRIES = new LinkedHashMap<>();

    private StaticGeoModelRegistry() {
    }

    public static void register(
            Identifier modelId,
            Identifier geoModelId,
            Matrix4f rootTransform,
            GeoModel<?> geoModel,
            StaticGeoRenderMode renderMode
    ) {
        register(modelId, geoModelId, rootTransform, geoModel, state -> renderMode);
    }

    public static void register(
            Identifier modelId,
            Identifier geoModelId,
            Matrix4f rootTransform,
            GeoModel<?> geoModel,
            StaticGeoRenderModeSelector renderModeSelector
    ) {
        ENTRIES.put(modelId, new Entry(geoModelId, new Matrix4f(rootTransform), geoModel, renderModeSelector));
    }

    public static Entry lookup(Identifier modelId) {
        StaticGeoModelAutoDiscovery.ensureDiscovered();
        Entry direct = ENTRIES.get(modelId);
        if (direct != null) {
            return direct;
        }
        if (modelId instanceof ModelIdentifier modelIdentifier && "inventory".equals(modelIdentifier.getVariant())) {
            Identifier plainModelId = Identifier.of(modelIdentifier.getNamespace(), modelIdentifier.getPath());
            Entry plainEntry = ENTRIES.get(plainModelId);
            if (plainEntry != null) {
                return plainEntry;
            }

            return ENTRIES.get(Identifier.of(modelIdentifier.getNamespace(), "block/" + modelIdentifier.getPath()));
        }
        return null;
    }

    public record Entry(
            Identifier geoModelId,
            Matrix4f rootTransform,
            GeoModel<?> geoModelDefinition,
            StaticGeoRenderModeSelector renderModeSelector
    ) {
    }
}
