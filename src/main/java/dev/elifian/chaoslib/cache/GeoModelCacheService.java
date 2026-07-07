package dev.elifian.chaoslib.cache;

import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.loading.GeoModelLoader;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class GeoModelCacheService {
    private final Map<Identifier, BakedGeoModel> modelCache = new ConcurrentHashMap<>();

    public BakedGeoModel get(Identifier location) {
        return this.modelCache.computeIfAbsent(location, GeoModelLoader::load);
    }

    public BakedGeoModel get(Identifier location, ResourceManager resourceManager) {
        return this.modelCache.computeIfAbsent(location, key -> GeoModelLoader.load(key, resourceManager));
    }

    public void clear() {
        this.modelCache.clear();
    }
}
