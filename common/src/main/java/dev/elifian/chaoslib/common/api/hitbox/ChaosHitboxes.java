package dev.elifian.chaoslib.common.api.hitbox;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxes;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosEntityHitboxes;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosHitboxRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Registers hitbox providers for blocks, block entity types, entity types and tags, and reads the resulting parts.
 * Blocks, block entities and entities of your own may implement {@link ChaosHitboxProvider} instead of registering.
 * Register on both sides during mod initialisation; a later registration for the same key replaces the earlier one.
 * When several apply to one block, the block entity instance wins over its type, the type over the block and the
 * block over a tag; for entities the instance wins over the type and the type over a tag.
 */
@ChaosApi.Since("3.1.0")
public final class ChaosHitboxes {
    private ChaosHitboxes() {
    }

    public static void block(Block block, ChaosHitboxProvider<ChaosHitboxBlock> provider) {
        ChaosHitboxRegistry.block(block, provider);
    }

    public static void block(TagKey<Block> tag, ChaosHitboxProvider<ChaosHitboxBlock> provider) {
        ChaosHitboxRegistry.blockTag(tag, provider);
    }

    /** The provider receives the block entity itself; without a loaded block entity the block keeps vanilla shapes. */
    public static <T extends BlockEntity> void blockEntity(BlockEntityType<T> type, ChaosHitboxProvider<? super T> provider) {
        ChaosHitboxRegistry.blockEntity(type, provider);
    }

    public static <E extends Entity> void entity(EntityType<E> type, ChaosHitboxProvider<? super E> provider) {
        ChaosHitboxRegistry.entity(type, provider);
    }

    public static void entity(TagKey<EntityType<?>> tag, ChaosHitboxProvider<Entity> provider) {
        ChaosHitboxRegistry.entityTag(tag, provider);
    }

    /**
     * Parts of the block at pos in world space, empty when no provider covers it or the level is a contraption,
     * schematic or ponder copy of blocks rather than a played world. partialTick 0 gives the pose of the current tick,
     * which collision and the server use; renderers pass the frame's partial tick.
     */
    public static List<ChaosHitbox> of(Level level, BlockPos pos, float partialTick) {
        return ChaosBlockHitboxes.parts(level, pos, level.getBlockState(pos), partialTick);
    }

    /** Parts of the entity in world space, empty when no provider covers it; partialTick as in {@link #of(Level, BlockPos, float)}. */
    public static List<ChaosHitbox> of(Entity entity, float partialTick) {
        return ChaosEntityHitboxes.parts(entity, partialTick);
    }
}
