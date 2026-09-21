package dev.elifian.chaoslib.multipart.runtime;

import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.cache.object.GeoBone;
import dev.elifian.chaoslib.loading.GeoModelLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-evaluator model and ancestor-bone cache, keyed by the last seen {@link ResourceManager}.
 * <p>
 * {@link GeoModelLoader#load(ResourceLocation, ResourceManager)} re-parses and rebuilds the model on every
 * call; this cache is what makes repeated headless evaluation cheap. {@link GeoMultipartServerAnimationRuntime}
 * and {@link GeoMultipartClientAnimationRuntime} each own a private instance rather than sharing one: the
 * server and client resource managers are different objects even in a single-player JVM, so a shared cache
 * would invalidate itself on every call as the two sides' evaluations interleave.
 */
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

    /** Returns the bones whose local pose reaches a tracked bone: the tracked bones and their ancestors. */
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
