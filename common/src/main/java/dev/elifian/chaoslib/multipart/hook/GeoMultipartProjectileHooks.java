package dev.elifian.chaoslib.multipart.hook;

import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.mixin.multipart.server.ProjectileEntityAccessor;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartHitResult;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartProjectileHitHintStore;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartServerHitHelper;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Entry points used by the projectile multipart mixins, so every injection stays a single call.
 */
public final class GeoMultipartProjectileHooks {
    private GeoMultipartProjectileHooks() {
    }

    /**
     * Merges the closest multipart hit into a vanilla entity ray trace result.
     *
     * @return the multipart hit when it beats the vanilla one, otherwise {@code vanillaHit}
     */
    public static EntityHitResult mergeEntityHitResult(
            Level world,
            Entity source,
            Vec3 from,
            Vec3 to,
            AABB searchBox,
            Predicate<Entity> predicate,
            float margin,
            EntityHitResult vanillaHit
    ) {
        Predicate<Entity> entityFilter = source instanceof Projectile projectile
                ? candidate -> canProjectileHit(projectile, candidate)
                : predicate;

        return mergeHit(
                world,
                source,
                from,
                to,
                searchBox,
                entityFilter,
                margin,
                vanillaHit,
                part -> part.canBeHitByProjectile(source)
        );
    }

    /**
     * Merges the closest multipart hit into the arrow's own entity ray trace result.
     *
     * @return the multipart hit when it beats the vanilla one, otherwise {@code vanillaHit}
     */
    public static EntityHitResult mergeArrowHitResult(
            AbstractArrow arrow,
            Vec3 from,
            Vec3 to,
            EntityHitResult vanillaHit,
            IntOpenHashSet piercingIgnoreEntityIds
    ) {
        AABB searchBox = arrow.getBoundingBox().expandTowards(arrow.getDeltaMovement()).inflate(1.0d);
        return mergeHit(
                arrow.level(),
                arrow,
                from,
                to,
                searchBox,
                candidate -> canProjectileHit(arrow, candidate)
                        && (piercingIgnoreEntityIds == null || !piercingIgnoreEntityIds.contains(candidate.getId())),
                0.0f,
                vanillaHit,
                part -> part.canBeHitByProjectile(arrow)
        );
    }

    /**
     * Returns whether the given projectile may hit the given entity at all, mirroring vanilla's own filter.
     */
    public static boolean canProjectileHit(Projectile projectile, Entity candidate) {
        if (!candidate.isAlive() || candidate == projectile) {
            return false;
        }

        Entity owner = projectile.getOwner();
        boolean leftOwner = ((ProjectileEntityAccessor) projectile).isLeftOwner();
        return owner == null || leftOwner || !owner.isPassengerOfSameVehicle(candidate);
    }

    private static EntityHitResult mergeHit(
            Level world,
            Entity source,
            Vec3 from,
            Vec3 to,
            AABB searchBox,
            Predicate<Entity> entityFilter,
            float margin,
            EntityHitResult vanillaHit,
            Predicate<GeoEntityPart<?>> partFilter
    ) {
        double vanillaDistanceSquared = vanillaHit != null
                ? from.distanceToSqr(vanillaHit.getLocation())
                : Double.POSITIVE_INFINITY;

        Optional<GeoMultipartHitResult> multipartHit = GeoMultipartServerHitHelper.findWorldHit(
                world,
                source,
                from,
                to,
                searchBox,
                entityFilter,
                vanillaDistanceSquared,
                margin,
                collisionHalfExtents(source),
                partFilter
        );
        if (multipartHit.isEmpty()) {
            return vanillaHit;
        }

        GeoEntityPart<?> part = multipartHit.get().part();
        if (source instanceof Projectile projectile) {
            GeoMultipartProjectileHitHintStore.put(projectile, part.getOwner(), part.getTrackedBoneName(), world.getGameTime());
        }

        return new EntityHitResult(part.getOwner(), multipartHit.get().hitPos());
    }

    private static Vec3 collisionHalfExtents(Entity entity) {
        AABB box = entity.getBoundingBox();
        return new Vec3(
                (box.maxX - box.minX) * 0.5d,
                (box.maxY - box.minY) * 0.5d,
                (box.maxZ - box.minZ) * 0.5d
        );
    }
}
