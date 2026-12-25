package dev.elifian.chaoslib.common.api.animation;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.animatable.ChaosAnimated;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.engine.animation.ChaosAnimationRuntime;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;

/**
 * Animation controllers for entities and block entities whose classes you do not own, vanilla ones included. Each
 * instance gets its own {@link ChaosAnimated} with its own controllers, kept on the instance and dropped when it is
 * removed or unloaded. Classes of your own keep implementing {@link GeoAnimatable}, which wins over a registration.
 * Register on both sides during mod initialisation; a later registration for the same key replaces the earlier one, an
 * entity type wins over a tag. Safe to load on a dedicated server.
 */
@ChaosApi.Since("3.1.0")
public final class ChaosAnimations {
    private ChaosAnimations() {
    }

    public static <E extends Entity> void entity(EntityType<E> type, ChaosAnimationProvider<E> provider) {
        ChaosAnimationRuntime.entity(type, provider);
    }

    public static void entity(TagKey<EntityType<?>> tag, ChaosAnimationProvider<Entity> provider) {
        ChaosAnimationRuntime.entityTag(tag, provider);
    }

    public static <T extends BlockEntity> void blockEntity(BlockEntityType<T> type, ChaosAnimationProvider<T> provider) {
        ChaosAnimationRuntime.blockEntity(type, provider);
    }

    /** The entity itself when it implements {@link GeoAnimatable}, else its registered animatable, else null. */
    public static @Nullable GeoAnimatable of(Entity entity) {
        return ChaosAnimationRuntime.of(entity);
    }

    /** The block entity itself when it implements {@link GeoAnimatable}, else its registered animatable, else null. */
    public static @Nullable GeoAnimatable of(BlockEntity blockEntity) {
        return ChaosAnimationRuntime.of(blockEntity);
    }
}
