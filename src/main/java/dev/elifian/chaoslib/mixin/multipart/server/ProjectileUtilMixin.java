package dev.elifian.chaoslib.mixin.multipart.server;

import dev.elifian.chaoslib.multipart.interaction.GeoMultipartHitResult;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartProjectileHitHintStore;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartServerHitHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;
import java.util.function.Predicate;

@SuppressWarnings("AddedMixinMembersNamePattern")
@Mixin(ProjectileUtil.class)
abstract class ProjectileUtilMixin {
    @Inject(
            method = "getEntityCollision(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Box;Ljava/util/function/Predicate;)Lnet/minecraft/util/hit/EntityHitResult;",
            at = @At("RETURN"),
            cancellable = true
    )
    private static void appendMultipartEntityCollision(
            World world,
            Entity entity,
            Vec3d from,
            Vec3d to,
            Box searchBox,
            Predicate<Entity> predicate,
            CallbackInfoReturnable<EntityHitResult> cir
    ) {
        mergeMultipartCollision(world, entity, from, to, searchBox, predicate, 0.0f, cir);
    }

    @Inject(
            method = "getEntityCollision(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Box;Ljava/util/function/Predicate;F)Lnet/minecraft/util/hit/EntityHitResult;",
            at = @At("RETURN"),
            cancellable = true
    )
    private static void appendMultipartEntityCollisionWithMargin(
            World world,
            Entity entity,
            Vec3d from,
            Vec3d to,
            Box searchBox,
            Predicate<Entity> predicate,
            float margin,
            CallbackInfoReturnable<EntityHitResult> cir
    ) {
        mergeMultipartCollision(world, entity, from, to, searchBox, predicate, margin, cir);
    }

    @Unique
    private static void mergeMultipartCollision(
            World world,
            Entity entity,
            Vec3d from,
            Vec3d to,
            Box searchBox,
            Predicate<Entity> predicate,
            float margin,
            CallbackInfoReturnable<EntityHitResult> cir
    ) {
        double vanillaDistanceSquared = Double.POSITIVE_INFINITY;
        EntityHitResult vanillaHit = cir.getReturnValue();
        if (vanillaHit != null) {
            vanillaDistanceSquared = from.squaredDistanceTo(vanillaHit.getPos());
        }

        Vec3d multipartCollisionHalfExtents = multipartCollisionHalfExtents(entity);
        double multipartCollisionMargin = margin;

        Predicate<Entity> multipartPredicate = predicate;
        if (entity instanceof ProjectileEntity projectile) {
            multipartPredicate = candidate -> canMultipartProjectileHit(projectile, candidate);
        }

        Optional<GeoMultipartHitResult> multipartHit = GeoMultipartServerHitHelper.findWorldHit(
                world,
                entity,
                from,
                to,
                searchBox,
                multipartPredicate,
                vanillaDistanceSquared,
                multipartCollisionMargin,
                multipartCollisionHalfExtents
        );
        if (multipartHit.isEmpty()) {
            return;
        }

        if (entity instanceof ProjectileEntity projectile) {
            GeoMultipartProjectileHitHintStore.put(projectile, multipartHit.get().part().getOwner(), multipartHit.get().part().getTrackedBoneName(), world.getTime());
        }

        cir.setReturnValue(new EntityHitResult(multipartHit.get().part().getOwner(), multipartHit.get().hitPos()));
    }

    @Unique
    private static boolean canMultipartProjectileHit(ProjectileEntity projectile, Entity entity) {
        if (!entity.isAlive()) {
            return false;
        }

        if (entity == projectile) {
            return false;
        }

        Entity owner = projectile.getOwner();
        boolean leftOwner = ((ProjectileEntityAccessor) projectile).isLeftOwner();
        return owner == null || leftOwner || !owner.isConnectedThroughVehicle(entity);
    }

    @Unique
    private static Vec3d multipartCollisionHalfExtents(Entity entity) {
        Box box = entity.getBoundingBox();
        return new Vec3d(
                (box.maxX - box.minX) * 0.5d,
                (box.maxY - box.minY) * 0.5d,
                (box.maxZ - box.minZ) * 0.5d
        );
    }
}
