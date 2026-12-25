package dev.elifian.chaoslib.common.init;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.animation.ChaosAnimations;
import dev.elifian.chaoslib.common.api.block.ChaosBlockModels;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlocks;
import dev.elifian.chaoslib.common.api.example.ChaosExampleContent;
import dev.elifian.chaoslib.common.api.example.block.BellHitboxExample;
import dev.elifian.chaoslib.common.api.example.block.HitboxFanBlockEntity;
import dev.elifian.chaoslib.common.api.example.block.HitboxFanExample;
import dev.elifian.chaoslib.common.api.example.block.ItemPipeExample;
import dev.elifian.chaoslib.common.api.example.block.RetainedBlockExample;
import dev.elifian.chaoslib.common.api.example.block.RetainedChestExample;
import dev.elifian.chaoslib.common.api.example.block.RetainedLampExample;
import dev.elifian.chaoslib.common.api.example.block.VanillaBarrelAnimationExample;
import dev.elifian.chaoslib.common.api.example.block.VanillaLodestoneRetainedExample;
import dev.elifian.chaoslib.common.api.example.entity.AnimatedEntityExample;
import dev.elifian.chaoslib.common.api.example.entity.CowHitboxExample;
import dev.elifian.chaoslib.common.api.example.entity.DragonMobExample;
import dev.elifian.chaoslib.common.api.example.entity.GroundWalkerExample;
import dev.elifian.chaoslib.common.api.example.entity.MultipartMobExample;
import dev.elifian.chaoslib.common.api.example.entity.SpiderMobExample;
import dev.elifian.chaoslib.common.api.example.entity.TridentProjectileExample;
import dev.elifian.chaoslib.common.api.example.entity.VanillaPigAnimationExample;
import dev.elifian.chaoslib.common.api.example.entity.WallCrawlerExample;
import dev.elifian.chaoslib.common.api.example.item.TridentItemExample;
import dev.elifian.chaoslib.common.api.example.renderer.AnimatedEntityRetainedRenderer;
import dev.elifian.chaoslib.common.api.example.renderer.DragonMobRetainedRenderer;
import dev.elifian.chaoslib.common.api.example.renderer.CrawlerMobRetainedRenderer;
import dev.elifian.chaoslib.common.api.example.renderer.GroundWalkerRetainedRenderer;
import dev.elifian.chaoslib.common.api.example.renderer.MultipartMobRetainedRenderer;
import dev.elifian.chaoslib.common.api.example.renderer.SpiderMobRetainedRenderer;
import dev.elifian.chaoslib.common.api.example.renderer.TridentProjectileRetainedRenderer;
import dev.elifian.chaoslib.common.api.example.renderer.VanillaExampleRenderers;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxes;
import dev.elifian.chaoslib.common.config.ChaosLibCommonConfig;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityDispatcher;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityRenderers;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.function.Supplier;
//#if MC >= 26.3
//$$ import net.minecraft.core.registries.Registries;
//$$ import net.minecraft.resources.ResourceKey;
//$$ import net.minecraft.world.entity.EntityTypes;
//$$ import net.minecraft.world.level.block.entity.BlockEntityTypes;
//#endif

public final class ChaosExampleRegistrations {
    private static Supplier<EntityType<MultipartMobExample>> multipartEntity;
    private static Supplier<EntityType<DragonMobExample>> dragonEntity;
    private static Supplier<EntityType<SpiderMobExample>> spiderEntity;
    private static Supplier<EntityType<GroundWalkerExample>> groundWalkerEntity;
    private static Supplier<EntityType<WallCrawlerExample>> wallCrawlerEntity;
    private static Supplier<EntityType<TridentProjectileExample>> tridentProjectile;
    private static Supplier<TridentItemExample> tridentItem;
    private static Supplier<EntityType<AnimatedEntityExample>> animatedEntity;
    private static Supplier<Block> retainedBlock;
    private static Supplier<Block> retainedChest;
    private static Supplier<Block> retainedLamp;
    private static Supplier<BlockEntityType<HitboxFanBlockEntity>> hitboxFanType;

    private ChaosExampleRegistrations() {
    }

    public static void register() {
        registerMobs();
        registerBlocks();
        registerHitboxes();
        registerTrident();
    }

    private static void registerMobs() {
        multipartEntity = Services.REGISTRATION.registerEntityType(ChaosLib.id(ChaosExampleContent.MULTIPART_ENTITY_ID),
                () -> EntityType.Builder.of(MultipartMobExample::new, MobCategory.CREATURE)
                        .sized(0.9f, 1.9f)
                        .clientTrackingRange(10)
                        .build(entityKey(ChaosExampleContent.MULTIPART_ENTITY_ID)));

        dragonEntity = Services.REGISTRATION.registerEntityType(ChaosLib.id(ChaosExampleContent.DRAGON_ENTITY_ID),
                () -> EntityType.Builder.of(DragonMobExample::new, MobCategory.CREATURE)
                        .sized(1.6f, 1.4f)
                        .clientTrackingRange(12)
                        .build(entityKey(ChaosExampleContent.DRAGON_ENTITY_ID)));

        spiderEntity = Services.REGISTRATION.registerEntityType(ChaosLib.id(ChaosExampleContent.SPIDER_ENTITY_ID),
                () -> EntityType.Builder.of(SpiderMobExample::new, MobCategory.CREATURE)
                        .sized(1.0f, 0.8f)
                        .clientTrackingRange(10)
                        .build(entityKey(ChaosExampleContent.SPIDER_ENTITY_ID)));

        groundWalkerEntity = Services.REGISTRATION.registerEntityType(ChaosLib.id(ChaosExampleContent.GROUND_WALKER_ENTITY_ID),
                () -> EntityType.Builder.of(GroundWalkerExample::new, MobCategory.CREATURE)
                        .sized(1.0f, 0.8f)
                        .clientTrackingRange(10)
                        .build(entityKey(ChaosExampleContent.GROUND_WALKER_ENTITY_ID)));

        wallCrawlerEntity = Services.REGISTRATION.registerEntityType(ChaosLib.id(ChaosExampleContent.WALL_CRAWLER_ENTITY_ID),
                () -> EntityType.Builder.of(WallCrawlerExample::new, MobCategory.CREATURE)
                        .sized(1.0f, 0.8f)
                        .clientTrackingRange(10)
                        .build(entityKey(ChaosExampleContent.WALL_CRAWLER_ENTITY_ID)));

        animatedEntity = Services.REGISTRATION.registerEntityType(ChaosLib.id(ChaosExampleContent.ANIMATED_ENTITY_ID),
                () -> EntityType.Builder.of(AnimatedEntityExample::new, MobCategory.CREATURE)
                        .sized(0.8f, 1.6f)
                        .clientTrackingRange(10)
                        .build(entityKey(ChaosExampleContent.ANIMATED_ENTITY_ID)));
    }

    private static void registerBlocks() {
        retainedBlock = Services.REGISTRATION.registerBlock(ChaosLib.id(ChaosExampleContent.RETAINED_BLOCK_ID),
                () -> new RetainedBlockExample(blockProperties(ChaosExampleContent.RETAINED_BLOCK_ID).mapColor(MapColor.STONE).strength(3.0f).sound(SoundType.STONE).noOcclusion()));

        Services.REGISTRATION.registerItem(ChaosLib.id(ChaosExampleContent.RETAINED_BLOCK_ID),
                () -> new BlockItem(retainedBlock.get(), blockItemProperties(ChaosExampleContent.RETAINED_BLOCK_ID)));

        retainedChest = Services.REGISTRATION.registerBlock(ChaosLib.id(ChaosExampleContent.RETAINED_CHEST_ID),
                () -> new RetainedChestExample(blockProperties(ChaosExampleContent.RETAINED_CHEST_ID).mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD)));

        Services.REGISTRATION.registerItem(ChaosLib.id(ChaosExampleContent.RETAINED_CHEST_ID),
                () -> new BlockItem(retainedChest.get(), blockItemProperties(ChaosExampleContent.RETAINED_CHEST_ID)));

        Supplier<Block> itemPipe = Services.REGISTRATION.registerBlock(ChaosLib.id(ChaosExampleContent.ITEM_PIPE_ID),
                () -> new ItemPipeExample(blockProperties(ChaosExampleContent.ITEM_PIPE_ID).mapColor(MapColor.METAL).strength(1.0f).sound(SoundType.COPPER).noOcclusion()));

        Services.REGISTRATION.registerItem(ChaosLib.id(ChaosExampleContent.ITEM_PIPE_ID),
                () -> new BlockItem(itemPipe.get(), blockItemProperties(ChaosExampleContent.ITEM_PIPE_ID)));

        retainedLamp = Services.REGISTRATION.registerBlock(ChaosLib.id(ChaosExampleContent.RETAINED_LAMP_ID),
                () -> new RetainedLampExample(blockProperties(ChaosExampleContent.RETAINED_LAMP_ID).mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.5f).sound(SoundType.GLASS).lightLevel(state -> 15), RetainedLampExample.BLUE_LIGHT, RetainedLampExample.BLUE_TEXTURE));

        Services.REGISTRATION.registerItem(ChaosLib.id(ChaosExampleContent.RETAINED_LAMP_ID),
                () -> new BlockItem(retainedLamp.get(), blockItemProperties(ChaosExampleContent.RETAINED_LAMP_ID)));

        Supplier<Block> whiteLamp = Services.REGISTRATION.registerBlock(ChaosLib.id(ChaosExampleContent.RETAINED_WHITE_LAMP_ID),
                () -> new RetainedLampExample(blockProperties(ChaosExampleContent.RETAINED_WHITE_LAMP_ID).mapColor(MapColor.SNOW).strength(0.5f).sound(SoundType.GLASS).lightLevel(state -> 15), RetainedLampExample.WHITE_LIGHT, RetainedLampExample.WHITE_TEXTURE));

        Services.REGISTRATION.registerItem(ChaosLib.id(ChaosExampleContent.RETAINED_WHITE_LAMP_ID),
                () -> new BlockItem(whiteLamp.get(), blockItemProperties(ChaosExampleContent.RETAINED_WHITE_LAMP_ID)));
    }

    private static void registerHitboxes() {
        Supplier<Block> fan = Services.REGISTRATION.registerBlock(ChaosLib.id(ChaosExampleContent.HITBOX_FAN_ID), () -> new HitboxFanExample(blockProperties(ChaosExampleContent.HITBOX_FAN_ID).mapColor(MapColor.METAL).strength(1.0f).sound(SoundType.COPPER).noOcclusion(), () -> hitboxFanType.get()));
        hitboxFanType = Services.REGISTRATION.registerBlockEntityType(ChaosLib.id(ChaosExampleContent.HITBOX_FAN_ID), (pos, state) -> new HitboxFanBlockEntity(hitboxFanType.get(), pos, state), fan);
        Services.REGISTRATION.registerItem(ChaosLib.id(ChaosExampleContent.HITBOX_FAN_ID), () -> new BlockItem(fan.get(), blockItemProperties(ChaosExampleContent.HITBOX_FAN_ID)));
        registerVanillaExamples();
    }

    private static void registerTrident() {
        tridentProjectile = Services.REGISTRATION.registerEntityType(ChaosLib.id(ChaosExampleContent.TRIDENT_PROJECTILE_ID),
                () -> EntityType.Builder.<TridentProjectileExample>of(TridentProjectileExample::new, MobCategory.MISC)
                        .sized(0.5f, 0.5f)
                        .clientTrackingRange(4)
                        .updateInterval(20)
                        .build(entityKey(ChaosExampleContent.TRIDENT_PROJECTILE_ID)));

        tridentItem = Services.REGISTRATION.registerItem(ChaosLib.id(ChaosExampleContent.TRIDENT_ITEM_ID),
                () -> new TridentItemExample(itemProperties(ChaosExampleContent.TRIDENT_ITEM_ID).stacksTo(1).durability(250)));

        Services.REGISTRATION.registerAttributes(multipartEntity, () -> MultipartMobExample.createAttributes().build());
        Services.REGISTRATION.registerAttributes(dragonEntity, () -> DragonMobExample.createAttributes().build());
        Services.REGISTRATION.registerAttributes(spiderEntity, () -> SpiderMobExample.createAttributes().build());
        Services.REGISTRATION.registerAttributes(groundWalkerEntity, () -> GroundWalkerExample.createAttributes().build());
        Services.REGISTRATION.registerAttributes(wallCrawlerEntity, () -> WallCrawlerExample.createAttributes().build());
        Services.REGISTRATION.registerAttributes(animatedEntity, () -> AnimatedEntityExample.createAttributes().build());
    }

    public static void publish() {
        if (!ChaosLibCommonConfig.examplesEnabled()) return;
        ChaosExampleContent.setMultipartEntity(multipartEntity.get());
        ChaosExampleContent.setDragonEntity(dragonEntity.get());
        ChaosExampleContent.setSpiderEntity(spiderEntity.get());
        ChaosExampleContent.setGroundWalkerEntity(groundWalkerEntity.get());
        ChaosExampleContent.setWallCrawlerEntity(wallCrawlerEntity.get());
        ChaosExampleContent.setAnimatedEntity(animatedEntity.get());
        ChaosExampleContent.setRetainedBlock(retainedBlock.get());
        ChaosExampleContent.setRetainedChest(retainedChest.get());
        ChaosExampleContent.setRetainedLamp(retainedLamp.get());
        ChaosExampleContent.setTridentProjectile(tridentProjectile.get());
        ChaosExampleContent.setTridentItem(tridentItem.get());
    }

    @ClientOnly
    public static void registerRenderers() {
        Services.REGISTRATION.onRegisterRenderers(() -> {
            ChaosRetainedEntityRenderers.register(multipartEntity.get(), new MultipartMobRetainedRenderer());
            ChaosRetainedEntityRenderers.register(dragonEntity.get(), new DragonMobRetainedRenderer());
            ChaosRetainedEntityRenderers.register(spiderEntity.get(), new SpiderMobRetainedRenderer());
            ChaosRetainedEntityRenderers.register(groundWalkerEntity.get(), new GroundWalkerRetainedRenderer());
            ChaosRetainedEntityRenderers.register(wallCrawlerEntity.get(), new CrawlerMobRetainedRenderer());
            ChaosRetainedEntityRenderers.register(animatedEntity.get(), new AnimatedEntityRetainedRenderer());
            ChaosRetainedEntityRenderers.register(tridentProjectile.get(), new TridentProjectileRetainedRenderer());
        });
        Services.REGISTRATION.registerEntityRenderer(multipartEntity, ChaosRetainedEntityDispatcher::new);
        Services.REGISTRATION.registerEntityRenderer(dragonEntity, ChaosRetainedEntityDispatcher::new);
        Services.REGISTRATION.registerEntityRenderer(spiderEntity, ChaosRetainedEntityDispatcher::new);
        Services.REGISTRATION.registerEntityRenderer(groundWalkerEntity, ChaosRetainedEntityDispatcher::new);
        Services.REGISTRATION.registerEntityRenderer(wallCrawlerEntity, ChaosRetainedEntityDispatcher::new);
        Services.REGISTRATION.registerEntityRenderer(animatedEntity, ChaosRetainedEntityDispatcher::new);
        Services.REGISTRATION.registerEntityRenderer(tridentProjectile, ChaosRetainedEntityDispatcher::new);
        VanillaExampleRenderers.register();
    }

//#if MC >= 26.3
    //$$ private static ResourceKey<EntityType<?>> entityKey(String id) {
        //$$ return ResourceKey.create(Registries.ENTITY_TYPE, ChaosLib.id(id));
    //$$ }
//$$
    //$$ private static BlockBehaviour.Properties blockProperties(String id) {
        //$$ return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, ChaosLib.id(id)));
    //$$ }
//$$
    //$$ private static Item.Properties itemProperties(String id) {
        //$$ return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, ChaosLib.id(id)));
    //$$ }
//$$
    //$$ private static Item.Properties blockItemProperties(String id) {
        //$$ return itemProperties(id).useBlockDescriptionPrefix();
    //$$ }
//$$
    //$$ private static void registerVanillaExamples() {
        //$$ ChaosHitboxes.blockEntity(BlockEntityTypes.BELL, new BellHitboxExample());
        //$$ ChaosHitboxes.entity(EntityTypes.COW, new CowHitboxExample());
        //$$ ChaosAnimations.blockEntity(BlockEntityTypes.BARREL, new VanillaBarrelAnimationExample());
        //$$ ChaosBlockModels.hide(Blocks.BARREL);
        //$$ ChaosAnimations.entity(EntityTypes.PIG, new VanillaPigAnimationExample());
        //$$ ChaosRetainedBlocks.register(Blocks.LODESTONE, new VanillaLodestoneRetainedExample());
    //$$ }
//#else
    private static String entityKey(String id) {
        return id;
    }

    private static BlockBehaviour.Properties blockProperties(String id) {
        return BlockBehaviour.Properties.of();
    }

    private static Item.Properties itemProperties(String id) {
        return new Item.Properties();
    }

    private static Item.Properties blockItemProperties(String id) {
        return new Item.Properties();
    }

    private static void registerVanillaExamples() {
        ChaosHitboxes.blockEntity(BlockEntityType.BELL, new BellHitboxExample());
        ChaosHitboxes.entity(EntityType.COW, new CowHitboxExample());
        ChaosAnimations.blockEntity(BlockEntityType.BARREL, new VanillaBarrelAnimationExample());
        ChaosBlockModels.hide(Blocks.BARREL);
        ChaosAnimations.entity(EntityType.PIG, new VanillaPigAnimationExample());
        ChaosRetainedBlocks.register(Blocks.LODESTONE, new VanillaLodestoneRetainedExample());
    }
//#endif
}
