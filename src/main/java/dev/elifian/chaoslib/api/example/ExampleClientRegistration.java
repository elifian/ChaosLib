package dev.elifian.chaoslib.api.example;

import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.EntityType;
import net.minecraftforge.client.event.EntityRenderersEvent;

/**
 * Client-only renderer registration example.
 * Call from the consuming mod's client initialization after its registry objects are available.
 */
public final class ExampleClientRegistration {
    private ExampleClientRegistration() {
    }

    public static void register(
            EntityRenderersEvent.RegisterRenderers event,
            EntityType<AnimatedEntityExample> animatedEntityType,
            EntityType<MultipartMobExample> multipartMobType,
            BlockEntityType<ProceduralBlockEntityExample> proceduralBlockEntityType
    ) {
        event.registerEntityRenderer(animatedEntityType, AnimatedEntityRendererExample::new);
        event.registerEntityRenderer(multipartMobType, MultipartMobRendererExample::new);
        event.registerBlockEntityRenderer(proceduralBlockEntityType, ProceduralBlockRendererExample::new);
    }
}
