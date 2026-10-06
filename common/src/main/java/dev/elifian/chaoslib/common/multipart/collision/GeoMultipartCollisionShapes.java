package dev.elifian.chaoslib.common.multipart.collision;

import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartServerHitHelper;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockCollision;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

public final class GeoMultipartCollisionShapes {
    private GeoMultipartCollisionShapes() {
    }

    public static List<VoxelShape> appendCollisionShapes(
            CollisionGetter world,
            Entity entity,
            AABB searchBox,
            List<VoxelShape> vanillaShapes
    ) {
        ArrayList<VoxelShape> shapes = null;
        List<GeoMultipartEntity> worldEntities = GeoMultipartServerHitHelper.multipartEntitiesIn(world);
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
        List<VoxelShape> combined = shapes == null ? vanillaShapes : shapes;
        return ChaosRetainedBlockCollision.appendCollisionShapes(entity.level(), entity, searchBox, combined);
    }
}
