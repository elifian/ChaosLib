package dev.elifian.chaoslib.common.engine.animation;

import dev.elifian.chaoslib.common.api.animatable.ChaosAnimated;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.ChaosAnimationProvider;
import dev.elifian.chaoslib.common.engine.binding.ChaosBindings;
import dev.elifian.chaoslib.common.engine.binding.ChaosEntityBindings;
import java.util.function.Function;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;

/** Registered animation providers and the {@link ChaosAnimated} each foreign instance keeps in its holder slot. */
public final class ChaosAnimationRuntime {
    private static final ChaosEntityBindings<Function<Entity, @Nullable ChaosAnimated<?>>> ENTITIES = new ChaosEntityBindings<>();
    private static final ChaosBindings<BlockEntityType<?>, Function<BlockEntity, ChaosAnimated<?>>> BLOCK_ENTITIES = new ChaosBindings<>();

    private ChaosAnimationRuntime() {
    }

    public static <E extends Entity> void entity(EntityType<E> type, ChaosAnimationProvider<E> provider) {
        ENTITIES.put(type, new EntityBinding<>(type, provider)::animated);
    }

    public static void entityTag(TagKey<EntityType<?>> tag, ChaosAnimationProvider<Entity> provider) {
        ENTITIES.put(tag, entity -> new ChaosAnimated<>(entity, provider));
    }

    public static <T extends BlockEntity> void blockEntity(BlockEntityType<T> type, ChaosAnimationProvider<T> provider) {
        BLOCK_ENTITIES.put(type, new BlockEntityBinding<>(provider)::animated);
    }

    public static @Nullable GeoAnimatable of(Entity entity) {
        if (entity instanceof GeoAnimatable own) return own;
        return ENTITIES.isEmpty() ? null : resolve(entity, ENTITIES.find(entity.getType()));
    }

    public static @Nullable GeoAnimatable of(BlockEntity blockEntity) {
        if (blockEntity instanceof GeoAnimatable own) return own;
        return BLOCK_ENTITIES.isEmpty() ? null : resolve(blockEntity, BLOCK_ENTITIES.get(blockEntity.getType()));
    }

    /**
     * The owner itself when it implements {@link GeoAnimatable}, else the animatable in its slot, made by the factory
     * on first use; null when neither applies.
     */
    static <O> @Nullable GeoAnimatable resolve(O owner, @Nullable Function<? super O, @Nullable ChaosAnimated<?>> factory) {
        if (owner instanceof GeoAnimatable own) return own;
        if (factory == null) return null;
        ChaosAnimatedHolder holder = (ChaosAnimatedHolder) owner;
        ChaosAnimated<?> animated = holder.chaoslib$animated();
        if (animated == null) {
            animated = factory.apply(owner);
            holder.chaoslib$setAnimated(animated);
        }
        return animated;
    }

    /** Drops the owner's controllers when it is removed or unloaded; a later use starts them afresh. */
    public static void release(ChaosAnimatedHolder holder) {
        holder.chaoslib$setAnimated(null);
    }

    private record EntityBinding<E extends Entity>(EntityType<E> type, ChaosAnimationProvider<E> provider) {
        @Nullable ChaosAnimated<E> animated(Entity entity) {
            E typed = this.type.tryCast(entity);
            return typed == null ? null : new ChaosAnimated<>(typed, this.provider);
        }
    }

    private record BlockEntityBinding<T extends BlockEntity>(ChaosAnimationProvider<T> provider) {
        // Bindings are found by blockEntity.getType(), and a BlockEntityType<T> creates only T.
        @SuppressWarnings("unchecked")
        ChaosAnimated<T> animated(BlockEntity blockEntity) {
            return new ChaosAnimated<>((T) blockEntity, this.provider);
        }
    }
}
