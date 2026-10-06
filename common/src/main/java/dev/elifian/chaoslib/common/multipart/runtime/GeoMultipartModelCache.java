package dev.elifian.chaoslib.common.multipart.runtime;

import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.loading.GeoModelLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

final class GeoMultipartModelCache {
    private volatile ResourceManager resourceManager;
    private volatile Map<ResourceLocation, BakedGeoModel> models = new ConcurrentHashMap<>();
    private volatile Map<PosedBoneKey, Set<String>> posedBoneCache = new ConcurrentHashMap<>();

    BakedGeoModel loadModel(ResourceLocation id, ResourceManager resourceManager) {
        if (this.resourceManager != resourceManager) {
            this.resourceManager = resourceManager;
            this.models = new ConcurrentHashMap<>();
            this.posedBoneCache = new ConcurrentHashMap<>();
        }
        return this.models.computeIfAbsent(id, key -> GeoModelLoader.load(key, resourceManager));
    }

    Set<String> posedBones(ResourceLocation modelResource, BakedGeoModel model, Set<String> trackedBones) {
        if (trackedBones.isEmpty()) {
            return Set.of();
        }

        Map<PosedBoneKey, Set<String>> cache = this.posedBoneCache;
        PosedBoneKey key = new PosedBoneKey(modelResource, Set.copyOf(trackedBones));
        Set<String> cached = cache.get(key);
        if (cached != null) {
            return cached;
        }

        HashSet<String> posed = new HashSet<>();
        for (GeoBone bone : model.topLevelBones()) {
            collectPosedBones(bone, trackedBones, posed);
        }
        Set<String> resolved = Set.copyOf(posed);
        cache.put(key, resolved);
        return resolved;
    }

    private static boolean collectPosedBones(GeoBone bone, Set<String> trackedBones, Set<String> posed) {
        boolean posesTrackedBone = trackedBones.contains(bone.getName());
        for (GeoBone child : bone.getChildBones()) {
            posesTrackedBone |= collectPosedBones(child, trackedBones, posed);
        }
        if (posesTrackedBone) {
            posed.add(bone.getName());
        }
        return posesTrackedBone;
    }

    private record PosedBoneKey(ResourceLocation modelResource, Set<String> trackedBones) {
    }
}
