package dev.elifian.chaoslib.mixin.multipart.server;

import dev.elifian.chaoslib.multipart.hook.GeoMultipartEntityHooks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.CollisionGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * Extends vanilla space checks with exact multipart OBB collisions.
 * <p>
 * The Mixin annotation processor rejects injectors in interfaces on older loaders, so this stays an
 * overwrite that immediately delegates to {@link GeoMultipartEntityHooks#noCollision}.
 */
@Mixin(CollisionGetter.class)
public interface EntityViewMixin {
    /**
     * @author Elifian
     * @reason Include virtual multipart OBB collisions in vanilla ledge and space checks.
     */
    @Overwrite
    default boolean noCollision(Entity entity, AABB box) {
        return GeoMultipartEntityHooks.noCollision((CollisionGetter) this, entity, box);
    }
}
