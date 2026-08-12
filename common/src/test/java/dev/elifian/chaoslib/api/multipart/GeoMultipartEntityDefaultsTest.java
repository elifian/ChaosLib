package dev.elifian.chaoslib.api.multipart;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class GeoMultipartEntityDefaultsTest {
    @Test
    void stepUpDefaults() {
        Owner owner = new Owner();

        assertTrue(owner.hasMultipartStepUp());
        assertEquals(GeoMultipartStepHeight.vanilla(), owner.getMultipartStepUpHeight(null, null));
        assertFalse(owner.restrictsMultipartStepUpDirection(null, null));
        assertFalse(owner.allowsMultipartForcedPlayerPose());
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

    private static final class Owner implements GeoMultipartEntity {
        @Override
        public void registerMultipartParts(GeoMultipartPartRegistrar registrar) {
        }

        @Override
        public ResourceLocation getMultipartModelResource() {
            return null;
        }
    }
}
