package dev.elifian.chaoslib.common.mixin.multipart.server;

import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartEntityHooks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.CollisionGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(CollisionGetter.class)
public interface EntityViewMixin {
    @Overwrite
    default boolean noCollision(Entity entity, AABB box) {
        return GeoMultipartEntityHooks.noCollision((CollisionGetter) this, entity, box);
    }
}
