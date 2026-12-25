package dev.elifian.chaoslib.common.engine.hitbox;

import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxBlock;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxProvider;
import dev.elifian.chaoslib.common.engine.binding.ChaosBindings;
import dev.elifian.chaoslib.common.engine.binding.ChaosBlockBindings;
import dev.elifian.chaoslib.common.engine.binding.ChaosEntityBindings;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;

/** Registered providers, read without locks from any thread through the shared bindings. */
public final class ChaosHitboxRegistry {
    /** Owner {@link ChaosHitboxBlock}: the Block itself when it implements the provider, else a registered one. */
    static final ChaosBlockBindings<ChaosHitboxProvider<?>> BLOCKS = new ChaosBlockBindings<>(block -> block instanceof ChaosHitboxProvider<?> provider ? provider : null);
    static final ChaosBindings<BlockEntityType<?>, BlockEntityBinding<?>> BLOCK_ENTITIES = new ChaosBindings<>();
    static final ChaosEntityBindings<Function<Entity, @Nullable ChaosHitboxRig<?>>> ENTITIES = new ChaosEntityBindings<>();

    private ChaosHitboxRegistry() {
    }

    public static void block(Block block, ChaosHitboxProvider<ChaosHitboxBlock> provider) {
        BLOCKS.put(block, provider);
        ChaosBlockHitboxIndex.invalidate();
    }

    public static void blockTag(TagKey<Block> tag, ChaosHitboxProvider<ChaosHitboxBlock> provider) {
        BLOCKS.put(tag, provider);
        ChaosBlockHitboxIndex.invalidate();
    }

    public static <T extends BlockEntity> void blockEntity(BlockEntityType<T> type, ChaosHitboxProvider<? super T> provider) {
        BLOCK_ENTITIES.put(type, new BlockEntityBinding<>(type, provider));
        ChaosBlockHitboxIndex.invalidate();
    }

    public static <E extends Entity> void entity(EntityType<E> type, ChaosHitboxProvider<? super E> provider) {
        ENTITIES.put(type, new EntityBinding<>(type, provider)::rig);
    }

    public static void entityTag(TagKey<EntityType<?>> tag, ChaosHitboxProvider<Entity> provider) {
        ENTITIES.put(tag, entity -> new ChaosHitboxRig<>(entity, provider));
    }

    record BlockEntityBinding<T extends BlockEntity>(BlockEntityType<T> type, ChaosHitboxProvider<? super T> provider) {
        @Nullable
        ChaosHitboxRig<T> rig(Level level, BlockPos pos) {
            T blockEntity = this.type.getBlockEntity(level, pos);
            return blockEntity == null ? null : new ChaosHitboxRig<>(blockEntity, this.provider);
        }
    }

    private record EntityBinding<E extends Entity>(EntityType<E> type, ChaosHitboxProvider<? super E> provider) {
        @Nullable
        ChaosHitboxRig<E> rig(Entity entity) {
            E typed = this.type.tryCast(entity);
            return typed == null ? null : new ChaosHitboxRig<>(typed, this.provider);
        }
    }
}
