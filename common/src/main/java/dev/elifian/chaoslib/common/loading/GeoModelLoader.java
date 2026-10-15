package dev.elifian.chaoslib.common.loading;

import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.loading.json.FormatVersion;
import dev.elifian.chaoslib.common.loading.json.raw.Model;
import dev.elifian.chaoslib.common.loading.object.BakedModelFactory;
import dev.elifian.chaoslib.common.loading.object.GeometryTree;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.resources.ResourceLocation;
import java.util.function.Supplier;


public final class GeoModelLoader {
    private static Supplier<ResourceManager> clientResourceManager = () -> {
        throw new IllegalStateException("No client resource manager is registered");
    };
    private GeoModelLoader() {
    }

    public static BakedGeoModel load(ResourceLocation id) {
        return load(id, clientResourceManager.get());
    }

    public static void setClientResourceManager(Supplier<ResourceManager> supplier) {
        clientResourceManager = supplier;
    }

    public static BakedGeoModel load(ResourceLocation id, ResourceManager resourceManager) {
        try {
            Model model = FileLoader.loadModelFile(id, resourceManager);
            if (model.formatVersion() != FormatVersion.V_1_12_0
                && model.formatVersion() != FormatVersion.V_1_21_0) {
                throw new IllegalArgumentException(
                    "Unsupported Chaos geo model version. Supported versions: 1.12.0 and 1.21.x"
                );
            }

            return BakedModelFactory.getForNamespace(id.getNamespace())
                    .constructGeoModel(GeometryTree.fromModel(model));
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to load Chaos geo model " + id, exception);
        }
    }
}
