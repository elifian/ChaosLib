package dev.elifian.chaoslib.init;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.example.ChaosExampleContent;
import dev.elifian.chaoslib.api.example.block.ItemPipeExample;
import dev.elifian.chaoslib.api.example.block.RetainedBlockExample;
import dev.elifian.chaoslib.api.example.block.RetainedChestExample;
import dev.elifian.chaoslib.api.example.entity.AnimatedEntityExample;
import dev.elifian.chaoslib.api.example.entity.DragonMobExample;
import dev.elifian.chaoslib.api.example.entity.MultipartMobExample;
import dev.elifian.chaoslib.api.example.entity.TridentProjectileExample;
import dev.elifian.chaoslib.api.example.item.TridentItemExample;
import dev.elifian.chaoslib.api.example.renderer.AnimatedEntityRetainedRenderer;
import dev.elifian.chaoslib.api.example.renderer.DragonMobRetainedRenderer;
import dev.elifian.chaoslib.api.example.renderer.MultipartMobRetainedRenderer;
import dev.elifian.chaoslib.api.example.renderer.TridentProjectileRetainedRenderer;
import dev.elifian.chaoslib.engine.entity.ChaosRetainedEntityRenderers;
import dev.elifian.chaoslib.engine.entity.ChaosRetainedEntityDispatcher;
import dev.elifian.chaoslib.config.ChaosLibCommonConfig;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.platform.Services;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.function.Supplier;

/** The bundled examples: what they are and how they are built, in one place. */
public final class ChaosExampleRegistrations {
    private static Supplier<EntityType<MultipartMobExample>> multipartEntity;
    private static Supplier<EntityType<DragonMobExample>> dragonEntity;
    private static Supplier<EntityType<TridentProjectileExample>> tridentProjectile;
    private static Supplier<TridentItemExample> tridentItem;
    private static Supplier<EntityType<AnimatedEntityExample>> animatedEntity;
    private static Supplier<Block> retainedBlock;
    private static Supplier<Block> retainedChest;

    private ChaosExampleRegistrations() {
    }

    public static void register() {
        multipartEntity = Services.REGISTRATION.registerEntityType(
                ChaosLib.id(ChaosExampleContent.MULTIPART_ENTITY_ID),
                () -> EntityType.Builder.of(MultipartMobExample::new, MobCategory.CREATURE)
                        .sized(0.9f, 1.9f)
                        .clientTrackingRange(10)
                        .build(ChaosExampleContent.MULTIPART_ENTITY_ID)
        );

        dragonEntity = Services.REGISTRATION.registerEntityType(
                ChaosLib.id(ChaosExampleContent.DRAGON_ENTITY_ID),
                () -> EntityType.Builder.of(DragonMobExample::new, MobCategory.CREATURE)
                        .sized(1.6f, 1.4f)
                        .clientTrackingRange(12)
                        .build(ChaosExampleContent.DRAGON_ENTITY_ID)
        );

        animatedEntity = Services.REGISTRATION.registerEntityType(
                ChaosLib.id(ChaosExampleContent.ANIMATED_ENTITY_ID),
                () -> EntityType.Builder.of(AnimatedEntityExample::new, MobCategory.CREATURE)
                        .sized(0.8f, 1.6f)
                        .clientTrackingRange(10)
                        .build(ChaosExampleContent.ANIMATED_ENTITY_ID)
        );

        retainedBlock = Services.REGISTRATION.registerBlock(
                ChaosLib.id(ChaosExampleContent.RETAINED_BLOCK_ID),
                () -> new RetainedBlockExample(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.STONE)
                        .strength(3.0f)
                        .sound(SoundType.STONE)
                        .noOcclusion())
        );

        Services.REGISTRATION.registerItem(
                ChaosLib.id(ChaosExampleContent.RETAINED_BLOCK_ID),
                () -> new BlockItem(retainedBlock.get(), new Item.Properties())
        );

        retainedChest = Services.REGISTRATION.registerBlock(
                ChaosLib.id(ChaosExampleContent.RETAINED_CHEST_ID),
                () -> new RetainedChestExample(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.WOOD)
                        .strength(2.5f)
                        .sound(SoundType.WOOD))
        );

        Services.REGISTRATION.registerItem(
                ChaosLib.id(ChaosExampleContent.RETAINED_CHEST_ID),
                () -> new BlockItem(retainedChest.get(), new Item.Properties())
        );

        Supplier<Block> itemPipe = Services.REGISTRATION.registerBlock(
                ChaosLib.id(ChaosExampleContent.ITEM_PIPE_ID),
                () -> new ItemPipeExample(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .strength(1.0f)
                        .sound(SoundType.COPPER)
                        .noOcclusion())
        );

        Services.REGISTRATION.registerItem(
                ChaosLib.id(ChaosExampleContent.ITEM_PIPE_ID),
                () -> new BlockItem(itemPipe.get(), new Item.Properties())
        );


        tridentProjectile = Services.REGISTRATION.registerEntityType(
                ChaosLib.id(ChaosExampleContent.TRIDENT_PROJECTILE_ID),
                () -> EntityType.Builder.<TridentProjectileExample>of(TridentProjectileExample::new, MobCategory.MISC)
                        .sized(0.5f, 0.5f)
                        .clientTrackingRange(4)
                        .updateInterval(20)
                        .build(ChaosExampleContent.TRIDENT_PROJECTILE_ID)
        );

        tridentItem = Services.REGISTRATION.registerItem(
                ChaosLib.id(ChaosExampleContent.TRIDENT_ITEM_ID),
                () -> new TridentItemExample(new Item.Properties().stacksTo(1).durability(250))
        );

        Services.REGISTRATION.registerAttributes(multipartEntity, () -> MultipartMobExample.createAttributes().build());
        Services.REGISTRATION.registerAttributes(dragonEntity, () -> DragonMobExample.createAttributes().build());
        Services.REGISTRATION.registerAttributes(animatedEntity, () -> AnimatedEntityExample.createAttributes().build());
    }

    /**
     * Publishes the registered types once the platform has actually created them.
     */
    public static void publish() {
        if (!ChaosLibCommonConfig.examplesEnabled()) {
            return;
        }
        ChaosExampleContent.setMultipartEntity(multipartEntity.get());
        ChaosExampleContent.setDragonEntity(dragonEntity.get());
        ChaosExampleContent.setAnimatedEntity(animatedEntity.get());
        ChaosExampleContent.setRetainedBlock(retainedBlock.get());
        ChaosExampleContent.setRetainedChest(retainedChest.get());
        ChaosExampleContent.setTridentProjectile(tridentProjectile.get());
        ChaosExampleContent.setTridentItem(tridentItem.get());
    }

    @ClientOnly
    public static void registerRenderers() {
        Services.REGISTRATION.onRegisterRenderers(() -> {
            ChaosRetainedEntityRenderers.register(multipartEntity.get(), new MultipartMobRetainedRenderer());
            ChaosRetainedEntityRenderers.register(dragonEntity.get(), new DragonMobRetainedRenderer());
            ChaosRetainedEntityRenderers.register(animatedEntity.get(), new AnimatedEntityRetainedRenderer());
            ChaosRetainedEntityRenderers.register(tridentProjectile.get(), new TridentProjectileRetainedRenderer());
        });
        Services.REGISTRATION.registerEntityRenderer(multipartEntity, ChaosRetainedEntityDispatcher::new);
        Services.REGISTRATION.registerEntityRenderer(dragonEntity, ChaosRetainedEntityDispatcher::new);
        Services.REGISTRATION.registerEntityRenderer(animatedEntity, ChaosRetainedEntityDispatcher::new);
        Services.REGISTRATION.registerEntityRenderer(tridentProjectile, ChaosRetainedEntityDispatcher::new);
    }
}
