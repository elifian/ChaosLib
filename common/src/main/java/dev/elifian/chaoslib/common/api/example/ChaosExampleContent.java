package dev.elifian.chaoslib.common.api.example;

import dev.elifian.chaoslib.common.api.example.entity.AnimatedEntityExample;
import dev.elifian.chaoslib.common.api.example.entity.DragonMobExample;
import dev.elifian.chaoslib.common.api.example.entity.GroundWalkerExample;
import dev.elifian.chaoslib.common.api.example.entity.MultipartMobExample;
import dev.elifian.chaoslib.common.api.example.entity.SpiderMobExample;
import dev.elifian.chaoslib.common.api.example.entity.TridentProjectileExample;
import dev.elifian.chaoslib.common.api.example.entity.WallCrawlerExample;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Registry objects for the bundled examples. */
public final class ChaosExampleContent {
    public static final String MULTIPART_ENTITY_ID = "example_multipart_entity";
    public static final String DRAGON_ENTITY_ID = "example_dragon";
    public static final String SPIDER_ENTITY_ID = "example_spider";
    public static final String GROUND_WALKER_ENTITY_ID = "example_ground_walker";
    public static final String WALL_CRAWLER_ENTITY_ID = "example_wall_crawler";
    public static final String ANIMATED_ENTITY_ID = "example_animated_entity";
    public static final String RETAINED_BLOCK_ID = "example_retained_block";
    public static final String RETAINED_CHEST_ID = "example_retained_chest";
    public static final String ITEM_PIPE_ID = "example_item_pipe";
    public static final String RETAINED_LAMP_ID = "example_retained_lamp";
    public static final String HITBOX_FAN_ID = "example_hitbox_fan";
    public static final String RETAINED_WHITE_LAMP_ID = "example_retained_white_lamp";
    public static final String TRIDENT_ITEM_ID = "example_trident";
    public static final String TRIDENT_PROJECTILE_ID = "example_trident_projectile";

    private static EntityType<TridentProjectileExample> tridentProjectile;
    private static Item tridentItem;
    private static EntityType<MultipartMobExample> multipartEntity;
    private static EntityType<DragonMobExample> dragonEntity;
    private static EntityType<SpiderMobExample> spiderEntity;
    private static EntityType<GroundWalkerExample> groundWalkerEntity;
    private static EntityType<WallCrawlerExample> wallCrawlerEntity;
    private static EntityType<AnimatedEntityExample> animatedEntity;
    private static Block retainedBlock;
    private static Block retainedChest;
    private static Block retainedLamp;

    private ChaosExampleContent() {
    }

    public static EntityType<MultipartMobExample> multipartEntity() {
        return multipartEntity;
    }

    public static EntityType<DragonMobExample> dragonEntity() {
        return dragonEntity;
    }

    public static EntityType<SpiderMobExample> spiderEntity() {
        return spiderEntity;
    }

    public static EntityType<GroundWalkerExample> groundWalkerEntity() {
        return groundWalkerEntity;
    }

    public static EntityType<WallCrawlerExample> wallCrawlerEntity() {
        return wallCrawlerEntity;
    }

    public static EntityType<AnimatedEntityExample> animatedEntity() {
        return animatedEntity;
    }

    public static Block retainedBlock() {
        return retainedBlock;
    }

    public static Block retainedChest() {
        return retainedChest;
    }

    public static Block retainedLamp() {
        return retainedLamp;
    }


    public static EntityType<TridentProjectileExample> tridentProjectile() {
        return tridentProjectile;
    }

    public static Item tridentItem() {
        return tridentItem;
    }

    public static void setTridentProjectile(EntityType<TridentProjectileExample> type) {
        tridentProjectile = type;
    }

    public static void setTridentItem(Item item) {
        tridentItem = item;
    }

    public static void setMultipartEntity(EntityType<MultipartMobExample> type) {
        multipartEntity = type;
    }

    public static void setDragonEntity(EntityType<DragonMobExample> type) {
        dragonEntity = type;
    }

    public static void setSpiderEntity(EntityType<SpiderMobExample> type) {
        spiderEntity = type;
    }

    public static void setGroundWalkerEntity(EntityType<GroundWalkerExample> type) {
        groundWalkerEntity = type;
    }

    public static void setWallCrawlerEntity(EntityType<WallCrawlerExample> type) {
        wallCrawlerEntity = type;
    }

    public static void setAnimatedEntity(EntityType<AnimatedEntityExample> type) {
        animatedEntity = type;
    }

    public static void setRetainedBlock(Block block) {
        retainedBlock = block;
    }
    public static void setRetainedChest(Block block) {
        retainedChest = block;
    }
    public static void setRetainedLamp(Block block) {
        retainedLamp = block;
    }

}
