package dev.elifian.chaoslib.multipart.collision;

import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartServerHitHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * Hands multipart hitboxes to vanilla as collision shapes.
 * <p>
 * This is the same door vanilla uses for a boat or a shulker: the shape joins the list
 * {@code Entity#collide} solves against. The shapes are {@link GeoOrientedVoxelShape}, so the oriented
 * box survives - only the solver is vanilla's.
 */
public final class GeoMultipartCollisionShapes {
    private GeoMultipartCollisionShapes() {
    }

    /**
     * Returns the vanilla shape list with every nearby multipart hitbox that blocks the entity added.
     */
    public static List<VoxelShape> appendCollisionShapes(
            CollisionGetter world,
            Entity entity,
            AABB searchBox,
            List<VoxelShape> vanillaShapes
    ) {
        List<GeoMultipartEntity> worldEntities = GeoMultipartServerHitHelper.multipartEntitiesIn(world);
        if (worldEntities.isEmpty()) {
            return vanillaShapes;
        }

        ArrayList<VoxelShape> shapes = null;
        for (GeoMultipartEntity multipart : worldEntities) {
            if (!GeoMultipartServerHitHelper.isMultipartCandidate(world, entity, multipart, searchBox)) {
                continue;
            }

            for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(multipart)) {
                if (!state.enclosingBoxIntersects(searchBox, 0.0d) || !state.part().canCollideWith(entity)) {
                    continue;
                }

                if (shapes == null) {
                    shapes = new ArrayList<>(vanillaShapes.size() + 4);
                    shapes.addAll(vanillaShapes);
                }
                shapes.add(new GeoOrientedVoxelShape(state));
            }
        }

        return shapes == null ? vanillaShapes : shapes;
    }
}
