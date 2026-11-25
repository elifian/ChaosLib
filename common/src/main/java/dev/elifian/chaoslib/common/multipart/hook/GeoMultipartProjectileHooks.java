package dev.elifian.chaoslib.common.multipart.hook;

import dev.elifian.chaoslib.common.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosEntityHitboxes;
import dev.elifian.chaoslib.common.mixin.multipart.server.ProjectileEntityAccessor;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartHitResult;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartProjectileHitHintStore;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartServerHitHelper;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.function.Predicate;
//#if MC >= 26.3
//$$ import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
//#else
import net.minecraft.world.entity.projectile.AbstractArrow;
//#endif

public final class GeoMultipartProjectileHooks {
    private GeoMultipartProjectileHooks() {
    }

    /** {@code source} is null for rays cast without an entity, as the Create Simulated optical sensor does; those keep the vanilla hit. */
    public static EntityHitResult mergeEntityHitResult(Level world, Entity source, Vec3 from, Vec3 to, AABB searchBox, Predicate<Entity> predicate, float margin, EntityHitResult vanillaHit) {
        if (source == null) return vanillaHit;
        Predicate<Entity> entityFilter = source instanceof Projectile projectile ? candidate -> canProjectileHit(projectile, candidate) : predicate;

        return mergeHit(world, source, from, to, searchBox, entityFilter, margin, vanillaHit, part -> part.canBeHitByProjectile(source));
    }

    public static EntityHitResult mergeArrowHitResult(AbstractArrow arrow, Vec3 from, Vec3 to, EntityHitResult vanillaHit, IntOpenHashSet piercingIgnoreEntityIds) {
        AABB searchBox = arrow.getBoundingBox().expandTowards(arrow.getDeltaMovement()).inflate(1.0d);
        Predicate<Entity> entityFilter = candidate -> canProjectileHit(arrow, candidate) && (piercingIgnoreEntityIds == null || !piercingIgnoreEntityIds.contains(candidate.getId()));

        return mergeHit(arrow.level(), arrow, from, to, searchBox, entityFilter, 0.0f, vanillaHit, part -> part.canBeHitByProjectile(arrow));
    }

    public static boolean canProjectileHit(Projectile projectile, Entity candidate) {
        if (!candidate.isAlive() || candidate == projectile) return false;

        Entity owner = projectile.getOwner();
        boolean leftOwner = ((ProjectileEntityAccessor) projectile).isLeftOwner();
        return owner == null || leftOwner || !owner.isPassengerOfSameVehicle(candidate);
    }

    private static EntityHitResult mergeHit(Level world, Entity source, Vec3 from, Vec3 to, AABB searchBox, Predicate<Entity> entityFilter, float margin, EntityHitResult entityHit, Predicate<GeoEntityPart<?>> partFilter) {
        EntityHitResult vanillaHit = ChaosEntityHitboxes.projectileHit(world, source, from, to, searchBox, entityFilter, entityHit);
        double vanillaDistanceSquared = vanillaHit != null ? from.distanceToSqr(vanillaHit.getLocation()) : Double.POSITIVE_INFINITY;

        Optional<GeoMultipartHitResult> multipartHit = GeoMultipartServerHitHelper.findWorldHit(world, source, from, to, searchBox, entityFilter, vanillaDistanceSquared, margin, collisionHalfExtents(source), partFilter);
        if (multipartHit.isEmpty()) return vanillaHit;

        GeoEntityPart<?> part = multipartHit.get().part();
        if (source instanceof Projectile projectile) {
            GeoMultipartProjectileHitHintStore.put(projectile, part.getOwner(), part.getTrackedBoneName(), ChaosTicks.of(world));
        }

        return new EntityHitResult(part.getOwner(), multipartHit.get().hitPos());
    }

    private static Vec3 collisionHalfExtents(Entity entity) {
        AABB box = entity.getBoundingBox();
        return new Vec3((box.maxX - box.minX) * 0.5d, (box.maxY - box.minY) * 0.5d, (box.maxZ - box.minZ) * 0.5d);
    }
}
