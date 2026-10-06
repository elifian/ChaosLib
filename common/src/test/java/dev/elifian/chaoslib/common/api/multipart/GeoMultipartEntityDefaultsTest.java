package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.ChaosLib;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class GeoMultipartEntityDefaultsTest {
    @Test
    void ownPosesAreServerPoses() {
        Owner owner = new Owner(true, null, null);

        assertEquals(GeoMultipartPoseSource.SERVER, owner.getMultipartPoseSource());
        assertTrue(owner.hasMultipartCollisions());
    }

    @Test
    void modelAloneIsVisualOnly() {
        Owner owner = new Owner(false, ChaosLib.id("model"), null);

        assertEquals(GeoMultipartPoseSource.CLIENT_VISUAL_ONLY, owner.getMultipartPoseSource());
        assertFalse(owner.hasMultipartCollisions());
    }

    @Test
    void modelAndAnimationRunOnServer() {
        Owner owner = new Owner(false, ChaosLib.id("model"), ChaosLib.id("animation"));

        assertEquals(GeoMultipartPoseSource.SERVER_ANIMATION, owner.getMultipartPoseSource());
        assertTrue(owner.hasMultipartCollisions());
    }

    @Test
    void stepHeightResolves() {
        assertEquals(0.6d, GeoMultipartStepHeight.vanilla().resolve(0.6d, 1.8d), 1.0e-9d);
        assertEquals(0.45d, GeoMultipartStepHeight.hitboxPercent(25.0d).resolve(0.6d, 1.8d), 1.0e-9d);
        assertEquals(0.625d, GeoMultipartStepHeight.voxels(10.0d).resolve(0.6d, 1.8d), 1.0e-9d);
    }

    @Test
    void globalRuleDenies() {
        GeoMultipartRule noCollision = (type, part, other) -> type != GeoMultipartInteractionType.COLLISION;

        assertTrue(GeoMultipartRules.allows(GeoMultipartInteractionType.COLLISION, null, null));
        GeoMultipartRules.register(noCollision);
        assertFalse(GeoMultipartRules.allows(GeoMultipartInteractionType.COLLISION, null, null));
        assertTrue(GeoMultipartRules.allows(GeoMultipartInteractionType.TARGETING, null, null));
        GeoMultipartRules.unregister(noCollision);
        assertTrue(GeoMultipartRules.allows(GeoMultipartInteractionType.COLLISION, null, null));
    }

    private record Owner(boolean ownPoses, ResourceLocation model, ResourceLocation animation) implements GeoMultipartEntity {
        @Override
        public void registerMultipartParts(GeoMultipartPartRegistrar registrar) {
        }

        @Override
        public ResourceLocation getMultipartModelResource() {
            return this.model;
        }

        @Override
        public ResourceLocation getMultipartAnimationResource() {
            return this.animation;
        }

        @Override
        public boolean writesOwnMultipartPoses() {
            return this.ownPoses;
        }
    }
}
