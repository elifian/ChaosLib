package dev.elifian.chaoslib.common.engine.block.vanilla;

import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTakeover.ModelSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ChaosVanillaTakeoverTest {
    private static final List<String> PARTS = List.of("bottom", "lid", "lock");

    @Test
    void takesTheVanillaRenderer() {
        assertTrue(ChaosVanillaTakeover.isVanillaRenderer(new VanillaRenderer(), VanillaRenderer.class));
    }

    @Test
    void leavesARendererSubclassToItsMod() {
        assertFalse(ChaosVanillaTakeover.isVanillaRenderer(new ReplacedRenderer(), VanillaRenderer.class));
    }

    @Test
    void leavesAnotherRendererToItsMod() {
        assertFalse(ChaosVanillaTakeover.isVanillaRenderer(new Object(), VanillaRenderer.class));
    }

    @Test
    void leavesATypeWithoutRendererAlone() {
        assertFalse(ChaosVanillaTakeover.isVanillaRenderer(null, VanillaRenderer.class));
    }

    @Test
    void bakesAModelWithEveryVanillaPartFromItsLayer() {
        assertEquals(ModelSource.LAYER, ModelSource.of(root(PARTS), PARTS));
    }

    @Test
    void leavesAModelMissingAVanillaPart() {
        assertEquals(ModelSource.FOREIGN_MODEL, ModelSource.of(root(List.of("bottom", "lid")), PARTS));
    }

    @Test
    void theLayerThatHoldsMostDecidesForTheWholeVisual() {
        assertEquals(ModelSource.EMF, ModelSource.LAYER.and(ModelSource.EMF));
        assertEquals(ModelSource.EMF_VERSION, ModelSource.EMF_VERSION.and(ModelSource.EMF));
        assertEquals(ModelSource.FOREIGN_MODEL, ModelSource.EMF.and(ModelSource.FOREIGN_MODEL));
    }

    private static ModelPart root(List<String> childNames) {
        Map<String, ModelPart> children = new HashMap<>();
        for (String name : childNames) children.put(name, new ModelPart(List.of(), Map.of()));
        return new ModelPart(List.of(), children);
    }

    private static class VanillaRenderer {
    }

    private static final class ReplacedRenderer extends VanillaRenderer {
    }
}
