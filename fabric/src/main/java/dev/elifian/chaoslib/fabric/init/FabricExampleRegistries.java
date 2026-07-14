package dev.elifian.chaoslib.fabric.init;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.example.AnimatedEntityExample;
import dev.elifian.chaoslib.api.example.ChaosExampleContent;
import dev.elifian.chaoslib.api.example.MultipartMobExample;
import dev.elifian.chaoslib.api.example.ProceduralBlockEntityExample;
import dev.elifian.chaoslib.api.example.ProceduralBlockExample;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class FabricExampleRegistries {
    private FabricExampleRegistries() {
    }

    public static void register() {
        EntityType<MultipartMobExample> multipartEntity = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                ChaosLib.id(ChaosExampleContent.MULTIPART_ENTITY_ID),
                EntityType.Builder.of(MultipartMobExample::new, MobCategory.CREATURE)
                        .sized(0.9f, 1.9f)
                        .clientTrackingRange(10)
                        .build(ChaosExampleContent.MULTIPART_ENTITY_ID)
        );

        EntityType<AnimatedEntityExample> animatedEntity = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                ChaosLib.id(ChaosExampleContent.ANIMATED_ENTITY_ID),
                EntityType.Builder.of(AnimatedEntityExample::new, MobCategory.CREATURE)
                        .sized(0.8f, 1.6f)
                        .clientTrackingRange(10)
                        .build(ChaosExampleContent.ANIMATED_ENTITY_ID)
        );

        Block proceduralBlock = Registry.register(
                BuiltInRegistries.BLOCK,
                ChaosLib.id(ChaosExampleContent.PROCEDURAL_BLOCK_ID),
                new ProceduralBlockExample(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.STONE)
                        .strength(3.0f)
                        .sound(SoundType.STONE)
                        .noOcclusion())
        );

        Registry.register(
                BuiltInRegistries.ITEM,
                ChaosLib.id(ChaosExampleContent.PROCEDURAL_BLOCK_ID),
                new BlockItem(proceduralBlock, new Item.Properties())
        );

        BlockEntityType<ProceduralBlockEntityExample> proceduralBlockEntity = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                ChaosLib.id(ChaosExampleContent.PROCEDURAL_BLOCK_ID),
                BlockEntityType.Builder.of(ProceduralBlockEntityExample::new, proceduralBlock).build(null)
        );

        ChaosExampleContent.setMultipartEntity(multipartEntity);
        ChaosExampleContent.setAnimatedEntity(animatedEntity);
        ChaosExampleContent.setProceduralBlock(proceduralBlock);
        ChaosExampleContent.setProceduralBlockEntity(proceduralBlockEntity);

        FabricDefaultAttributeRegistry.register(multipartEntity, MultipartMobExample.createAttributes());
        FabricDefaultAttributeRegistry.register(animatedEntity, AnimatedEntityExample.createAttributes());
    }
}
