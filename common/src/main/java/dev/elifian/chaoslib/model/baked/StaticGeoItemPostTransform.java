package dev.elifian.chaoslib.model.baked;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.platform.ClientOnly;

/**
 * Applies the item centering transform a static geo model bakes into its item quads.
 *
 * <p>NeoForge routes this through {@code BakedModel.applyTransform}, which vanilla calls while
 * setting up the item pose. Fabric has no such hook, so its item render path applies this
 * through a mixin instead -- otherwise an item drawn by a custom renderer would sit half a
 * block away from where the baked quads of the same model land.</p>
 */
@ClientOnly
public interface StaticGeoItemPostTransform {
    void applyStaticGeoItemPostTransform(PoseStack poseStack);
}
