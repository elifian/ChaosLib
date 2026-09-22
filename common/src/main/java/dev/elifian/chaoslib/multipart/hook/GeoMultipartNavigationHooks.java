package dev.elifian.chaoslib.multipart.hook;

import dev.elifian.chaoslib.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.multipart.collision.GeoMultipartCollisionView;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartServerHitHelper;
import dev.elifian.chaoslib.multipart.runtime.GeoMultipartManagerStore;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Entry point used by the pathfinding mixin, so mobs walk around virtual multipart hitboxes instead of
 * pathing straight through the body of a multipart entity.
 */
public final class GeoMultipartNavigationHooks {
    private static final Vec3 CELL_HALF_EXTENTS = new Vec3(0.5d, 0.5d, 0.5d);

    private GeoMultipartNavigationHooks() {
    }

    /**
     * Returns whether the path node at the given block position is occupied by a multipart hitbox.
     */
    public static boolean isPathBlocked(Mob mob, int x, int y, int z) {
        if (mob == null || GeoMultipartManagerStore.snapshotEntities().isEmpty()) {
            return false;
        }

        List<GeoMultipartEntity> worldEntities = GeoMultipartServerHitHelper.multipartEntitiesIn(mob.level());
        if (worldEntities.isEmpty()) {
            return false;
        }

        AABB cell = new AABB(x, y, z, x + 1, y + 1, z + 1);
        Vec3 center = cell.getCenter();
        for (GeoMultipartEntity multipart : worldEntities) {
            if (!multipart.getMultipartBroadPhaseBoundingBox().intersects(cell)) {
                continue;
            }

            for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(multipart)) {
                if (!state.enclosingBoxIntersects(cell, 0.0d) || !multipart.blocksMultipartNavigation(state.part())) {
                    continue;
                }

                if (state.part().intersectsAabb(state.pose(), center, CELL_HALF_EXTENTS.x, CELL_HALF_EXTENTS.y, CELL_HALF_EXTENTS.z)) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Returns whether a path node vanilla left walkable has to be turned into a blocked one because a
     * multipart hitbox occupies it.
     */
    public static boolean shouldBlockPathNode(Mob mob, int x, int y, int z, boolean alreadyBlocked) {
        return !alreadyBlocked && isPathBlocked(mob, x, y, z);
    }
}
