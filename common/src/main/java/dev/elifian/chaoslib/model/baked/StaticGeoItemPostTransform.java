package dev.elifian.chaoslib.model.baked;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.platform.ClientOnly;

/** Applies the item centering transform a static geo model bakes into its item quads. */
@ClientOnly
public interface StaticGeoItemPostTransform {
    void applyStaticGeoItemPostTransform(PoseStack poseStack);
}
