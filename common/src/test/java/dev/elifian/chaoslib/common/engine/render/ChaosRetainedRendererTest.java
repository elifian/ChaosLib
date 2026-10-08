package dev.elifian.chaoslib.common.engine.render;

import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityAppearance;
import dev.elifian.chaoslib.common.util.IdentifierUtil;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ChaosRetainedRendererTest {
    private record Model(ResourceLocation model, ResourceLocation texture, ResourceLocation animation, float boundingRadius)
            implements ChaosRetainedModel {
    }

    @Test
    void appearanceFollowsState() {
        ResourceLocation base = IdentifierUtil.id("chaoslibtest", "base");
        ChaosRenderPose pose = new SimpleChaosRenderPose(RawAnimation.begin().thenLoop("idle"), "idle");
        ChaosRetainedDefinition<String, String> definition = ChaosRetainedDefinition.<String, String>builder(new Model(base, base, base, 1.0f))
                .state(value -> value)
                .pose(value -> pose)
                .modelResource(value -> IdentifierUtil.id("chaoslibtest", "geo/" + value + ".json"))
                .animationResource(value -> IdentifierUtil.id("chaoslibtest", "animations/" + value + ".json"))
                .boundingRadius(String::length)
                .pass(ChaosRenderPass.dynamic("body", value -> new ChaosMaterial(
                        IdentifierUtil.id("chaoslibtest", "textures/" + value + ".png"),
                        ChaosMaterial.Mode.TRANSLUCENT), value -> true))
                .build();

        ChaosRetainedEntityAppearance appearance = definition.appearance("variant", definition.passes().get(0));

        assertEquals("chaoslibtest:geo/variant.json", appearance.model().toString());
        assertEquals("chaoslibtest:textures/variant.png", appearance.texture().toString());
        assertEquals("chaoslibtest:animations/variant.json", appearance.animation().toString());
        assertEquals(ChaosMaterial.Mode.TRANSLUCENT, appearance.materialMode());
        assertEquals(7.0f, appearance.boundingRadius());
    }
}
