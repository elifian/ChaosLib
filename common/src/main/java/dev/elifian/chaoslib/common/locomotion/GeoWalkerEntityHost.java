package dev.elifian.chaoslib.common.locomotion;

import dev.elifian.chaoslib.common.api.locomotion.GeoGait;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerEntity;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerSteering;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class GeoWalkerEntityHost implements GeoWalkerHost {
    private final Entity entity;
    private final GeoWalkerEntity walker;

    GeoWalkerEntityHost(Entity entity, GeoWalkerEntity walker) {
        this.entity = entity;
        this.walker = walker;
    }

    @Override
    public @Nullable Hit clip(Vector3dc from, Vector3dc to) {
        BlockHitResult hit = this.entity.level().clip(new ClipContext(new Vec3(from.x(), from.y(), from.z()), new Vec3(to.x(), to.y(), to.z()), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.entity));
        if (hit.getType() == HitResult.Type.MISS) return null;
        Vec3 location = hit.getLocation();
        Vector3d normal = new Vector3d(hit.getDirection().getStepX(), hit.getDirection().getStepY(), hit.getDirection().getStepZ());
        return new Hit(new Vector3d(location.x, location.y, location.z), normal, hit.isInside());
    }

    @Override
    public boolean isSolid(Vector3dc point) {
        Level level = this.entity.level();
        BlockPos pos = BlockPos.containing(point.x(), point.y(), point.z());
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    @Override
    public GeoGait gait() {
        return this.walker.getGait();
    }

    @Override
    public void steer(GeoWalkerSteering steering) {
        this.walker.steer(steering);
    }

    @Override
    public void footStep(Vector3dc position, Vector3dc down) {
        BlockPos pos = BlockPos.containing(position.x() + down.x() * 0.01d, position.y() + down.y() * 0.01d, position.z() + down.z() * 0.01d);
        this.walker.onFootStep(new Vec3(position.x(), position.y(), position.z()), this.entity.level().getBlockState(pos));
    }
}
