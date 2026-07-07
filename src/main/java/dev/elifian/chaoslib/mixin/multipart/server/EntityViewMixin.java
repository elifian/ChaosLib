package dev.elifian.chaoslib.mixin.multipart.server;

import dev.elifian.chaoslib.multipart.interaction.GeoMultipartServerHitHelper;
import net.minecraft.entity.Entity;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.CollisionView;
import net.minecraft.world.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * Extends vanilla space checks with exact multipart OBB collisions.
 */
@Mixin(CollisionView.class)
public interface EntityViewMixin {
    /**
     * @author Elifian
     * @reason Include virtual multipart OBB collisions in vanilla ledge and space checks.
     */
    @Overwrite
    default boolean isSpaceEmpty(Entity entity, Box box) {
        for (VoxelShape shape : ((CollisionView) this).getBlockCollisions(entity, box)) {
            if (!shape.isEmpty()) {
                return false;
            }
        }

        if (!((CollisionView) this).getEntityCollisions(entity, box).isEmpty()) {
            return false;
        }

        if (GeoMultipartServerHitHelper.hasMultipartCollision((CollisionView) this, entity, box)) {
            return false;
        }

        if (entity == null) {
            return true;
        }

        WorldBorder worldBorder = ((CollisionView) this).getWorldBorder();
        if (!worldBorder.canCollide(entity, box)) {
            return true;
        }

        return !VoxelShapes.matchesAnywhere(worldBorder.asVoxelShape(), VoxelShapes.cuboid(box), BooleanBiFunction.AND);
    }
}
