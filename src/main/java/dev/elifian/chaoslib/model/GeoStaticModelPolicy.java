package dev.elifian.chaoslib.model;

import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.model.baked.*;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.Set;

/**
 * Defines baked/static rendering policy for a geo model.
 */
public interface GeoStaticModelPolicy<T extends GeoAnimatable> {
    default @Nullable Identifier getStaticModelId() {
        Identifier baseId = deriveDefaultStaticModelBaseId(this.getStaticGeoModelResource());
        return baseId == null ? null : Identifier.of(baseId.getNamespace(), "block/" + baseId.getPath());
    }

    @Nullable Identifier getStaticGeoModelResource();

    default @Nullable Identifier getStaticItemModelId() {
        return deriveDefaultStaticModelBaseId(this.getStaticGeoModelResource());
    }

    default @Nullable Identifier getStaticItemGeoModelResource() {
        return this.getStaticGeoModelResource();
    }

    @Nullable Identifier getStaticTextureResource();

    Matrix4f getStaticItemRootTransform();

    StaticGeoRenderModeSelector getStaticItemRenderModeSelector();

    StaticGeoRenderModeSelector getStaticRenderModeSelector();

    boolean shouldRenderStaticEmissive(@Nullable BlockState state);

    AnimatedBoneSelection getStaticEmissiveBoneSelection(String variantKey);

    int getStaticEmissivePassCount();

    RenderLayer getStaticRenderLayer(@Nullable BlockState state);

    StaticGeoQuadCullingMode getStaticQuadCullingMode(@Nullable BlockState state);

    Map<String, StaticGeoBonePose> getBoneRestPoses();

    AutoStaticPoseConfig getAutoStaticPoseConfig();

    Object createFrozenPoseCacheKey(T animatable, BakedGeoModel model, Map<String, StaticGeoBonePose> frozenBonePoses);

    StaticGeoStatePoseProfile getStaticStatePoseProfile();

    Set<String> getStaticPoseVariantKeys();

    String getStaticPoseVariantKey(@Nullable BlockState state);

    Map<String, StaticGeoBonePose> getBoneRestPoses(String variantKey);

    Set<String> getStaticBoneNames(BakedGeoModel model, StaticGeoRenderMode renderMode);

    Set<String> getStaticEmissiveBoneNames(BakedGeoModel model, String variantKey, StaticGeoRenderMode renderMode);

    private static @Nullable Identifier deriveDefaultStaticModelBaseId(@Nullable Identifier staticGeoModelId) {
        if (staticGeoModelId == null) {
            return null;
        }

        String path = staticGeoModelId.getPath();
        if (!path.startsWith("geo/") || !path.endsWith(".geo.json")) {
            return null;
        }

        String basePath = path.substring("geo/".length(), path.length() - ".geo.json".length());
        if (basePath.isBlank()) {
            return null;
        }

        return Identifier.of(staticGeoModelId.getNamespace(), basePath);
    }
}
