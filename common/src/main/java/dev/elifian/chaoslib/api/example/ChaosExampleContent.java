package dev.elifian.chaoslib.api.example;

import dev.elifian.chaoslib.api.example.block.ProceduralBlockEntityExample;
import dev.elifian.chaoslib.api.example.entity.AnimatedEntityExample;
import dev.elifian.chaoslib.api.example.entity.DragonMobExample;
import dev.elifian.chaoslib.api.example.entity.MultipartMobExample;
import dev.elifian.chaoslib.api.example.entity.TridentProjectileExample;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Registry objects for the bundled examples. */
public final class ChaosExampleContent {
    public static final String MULTIPART_ENTITY_ID = "example_multipart_entity";
    public static final String DRAGON_ENTITY_ID = "example_dragon";
    public static final String ANIMATED_ENTITY_ID = "example_animated_entity";
    public static final String PROCEDURAL_BLOCK_ID = "example_procedural_block";
    public static final String TRIDENT_ITEM_ID = "example_trident";
    public static final String TRIDENT_PROJECTILE_ID = "example_trident_projectile";

    private static EntityType<TridentProjectileExample> tridentProjectile;
    private static Item tridentItem;
    private static EntityType<MultipartMobExample> multipartEntity;
    private static EntityType<DragonMobExample> dragonEntity;
    private static EntityType<AnimatedEntityExample> animatedEntity;
    private static Block proceduralBlock;
    private static BlockEntityType<ProceduralBlockEntityExample> proceduralBlockEntity;

    private ChaosExampleContent() {
    }

    public static EntityType<MultipartMobExample> multipartEntity() {
        return multipartEntity;
    }

    public static EntityType<DragonMobExample> dragonEntity() {
        return dragonEntity;
    }

    public static EntityType<AnimatedEntityExample> animatedEntity() {
        return animatedEntity;
    }

    public static Block proceduralBlock() {
        return proceduralBlock;
    }

    public static BlockEntityType<ProceduralBlockEntityExample> proceduralBlockEntity() {
        return proceduralBlockEntity;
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

    public static void setAnimatedEntity(EntityType<AnimatedEntityExample> type) {
        animatedEntity = type;
    }

    public static void setProceduralBlock(Block block) {
        proceduralBlock = block;
    }

    public static void setProceduralBlockEntity(BlockEntityType<ProceduralBlockEntityExample> type) {
        proceduralBlockEntity = type;
    }
}
