package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.example.AnimatedEntityExample;
import dev.elifian.chaoslib.api.example.ChaosExampleContent;
import dev.elifian.chaoslib.api.example.AnimatedEntityRendererExample;
import dev.elifian.chaoslib.api.example.MultipartMobExample;
import dev.elifian.chaoslib.api.example.MultipartMobRendererExample;
import dev.elifian.chaoslib.api.example.ProceduralBlockEntityExample;
import dev.elifian.chaoslib.api.example.ProceduralBlockExample;
import dev.elifian.chaoslib.api.example.ProceduralBlockRendererExample;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModExampleRegistries {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ChaosLib.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ChaosLib.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ChaosLib.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ChaosLib.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<MultipartMobExample>> EXAMPLE_MULTIPART_ENTITY =
            ENTITY_TYPES.register("example_multipart_entity", () -> EntityType.Builder
                    .of(MultipartMobExample::new, MobCategory.CREATURE)
                    .sized(0.9f, 1.9f)
                    .clientTrackingRange(10)
                    .build("example_multipart_entity"));

    public static final DeferredHolder<EntityType<?>, EntityType<AnimatedEntityExample>> EXAMPLE_ANIMATED_ENTITY =
            ENTITY_TYPES.register("example_animated_entity", () -> EntityType.Builder
                    .of(AnimatedEntityExample::new, MobCategory.CREATURE)
                    .sized(0.8f, 1.6f)
                    .clientTrackingRange(10)
                    .build("example_animated_entity"));

    public static final DeferredBlock<Block> EXAMPLE_PROCEDURAL_BLOCK = BLOCKS.register("example_procedural_block",
            () -> new ProceduralBlockExample(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(3.0f)
                    .sound(SoundType.STONE)
                    .noOcclusion()));

    public static final DeferredItem<BlockItem> EXAMPLE_PROCEDURAL_BLOCK_ITEM =
            ITEMS.registerSimpleBlockItem("example_procedural_block", EXAMPLE_PROCEDURAL_BLOCK);

    public static final Supplier<BlockEntityType<ProceduralBlockEntityExample>> EXAMPLE_PROCEDURAL_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("example_procedural_block", () -> BlockEntityType.Builder
                    .of(ProceduralBlockEntityExample::new, EXAMPLE_PROCEDURAL_BLOCK.get())
                    .build(null));

    private ModExampleRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
        BLOCKS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        ITEMS.register(modEventBus);

        modEventBus.addListener(ModExampleRegistries::onCreateAttributes);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            modEventBus.addListener(ModExampleRegistries::onRegisterRenderers);
        }
    }

    private static void publishExampleContent() {
        ChaosExampleContent.setMultipartEntity(EXAMPLE_MULTIPART_ENTITY.get());
        ChaosExampleContent.setAnimatedEntity(EXAMPLE_ANIMATED_ENTITY.get());
        ChaosExampleContent.setProceduralBlock(EXAMPLE_PROCEDURAL_BLOCK.get());
        ChaosExampleContent.setProceduralBlockEntity(EXAMPLE_PROCEDURAL_BLOCK_ENTITY.get());
    }

    private static void onCreateAttributes(EntityAttributeCreationEvent event) {
        publishExampleContent();
        event.put(EXAMPLE_MULTIPART_ENTITY.get(), MultipartMobExample.createAttributes().build());
        event.put(EXAMPLE_ANIMATED_ENTITY.get(), AnimatedEntityExample.createAttributes().build());
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        publishExampleContent();
        event.registerEntityRenderer(EXAMPLE_MULTIPART_ENTITY.get(), MultipartMobRendererExample::new);
        event.registerEntityRenderer(EXAMPLE_ANIMATED_ENTITY.get(), AnimatedEntityRendererExample::new);
        event.registerBlockEntityRenderer(EXAMPLE_PROCEDURAL_BLOCK_ENTITY.get(), ProceduralBlockRendererExample::new);
    }
}
