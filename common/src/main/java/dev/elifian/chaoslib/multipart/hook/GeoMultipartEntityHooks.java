package dev.elifian.chaoslib.multipart.hook;

import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.multipart.collision.GeoMultipartCollisionShapes;
import dev.elifian.chaoslib.multipart.collision.GeoMultipartCollisionSolver;
import dev.elifian.chaoslib.multipart.collision.GeoOrientedVoxelShape;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartAttackStrength;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartDamageDispatcher;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartServerHitHelper;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartUseDispatcher;
import dev.elifian.chaoslib.multipart.runtime.GeoMultipartManagerStore;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Entry points used by the multipart mixins, so every injection stays a single call.
 * <p>
 * Every method is safe to call for arbitrary entities: non-multipart entities fall through unchanged.
 * Third parties that need to alter multipart behaviour should prefer the
 * {@link dev.elifian.chaoslib.api.multipart.GeoMultipartEntity} overrides and
 * {@link dev.elifian.chaoslib.api.multipart.GeoMultipartRules}; mixing into these hooks is the last
 * resort for cases the API does not cover.
 */
public final class GeoMultipartEntityHooks {
    private GeoMultipartEntityHooks() {
    }

    /**
     * Clips movement already resolved by vanilla against virtual multipart hitboxes.
     */
    public static Vec3 collide(CollisionGetter world, Entity entity, AABB box, Vec3 resolvedMovement) {
        return GeoMultipartServerHitHelper.adjustMovementForMultipartCollisions(world, entity, box, resolvedMovement);
    }

    /**
     * Adds multipart hitboxes to the shape list vanilla movement is solved against, so vanilla's own
     * solver handles them - axis order, step-up, sneak-edge, auto-jump and {@code onGround} included.
     */
    public static List<VoxelShape> collectCollisionShapes(Entity entity, AABB searchBox, List<VoxelShape> vanillaShapes) {
        return GeoMultipartCollisionShapes.appendCollisionShapes(entity.level(), entity, searchBox, vanillaShapes);
    }

    /**
     * Vanilla 1.21 derives step heights from every shape's Y coordinates. An oriented multipart shape
     * can only expose its axis-aligned envelope there, so feeding it into that calculation turns the
     * envelope's top into a fake step and lifts entities beside a rotated part. Multipart slopes are
     * handled from their real OBB faces instead.
     */
    public static List<VoxelShape> filterVanillaStepHeightShapes(List<VoxelShape> shapes) {
        int firstOriented = -1;
        for (int index = 0; index < shapes.size(); index++) {
            if (shapes.get(index) instanceof GeoOrientedVoxelShape) {
                firstOriented = index;
                break;
            }
        }
        if (firstOriented < 0) {
            return shapes;
        }

        ArrayList<VoxelShape> filtered = new ArrayList<>(shapes.size() - 1);
        filtered.addAll(shapes.subList(0, firstOriented));
        for (int index = firstOriented + 1; index < shapes.size(); index++) {
            VoxelShape shape = shapes.get(index);
            if (!(shape instanceof GeoOrientedVoxelShape)) {
                filtered.add(shape);
            }
        }
        return filtered;
    }

    /**
     * Adds smooth uphill movement over real standable multipart faces after vanilla movement clipping.
     */
    public static Vec3 resolveSlopeAscent(Entity entity, Vec3 desiredMovement, Vec3 resolvedMovement) {
        return GeoMultipartCollisionSolver.resolveSlopeAscent(entity, desiredMovement, resolvedMovement);
    }

    /**
     * Full replacement for {@code CollisionGetter#noCollision(Entity, AABB)}: vanilla block, entity and
     * world border checks plus virtual multipart hitboxes.
     */
    public static boolean noCollision(CollisionGetter world, Entity entity, AABB box) {
        return GeoMultipartServerHitHelper.isSpaceEmptyIncludingMultipart(world, entity, box);
    }

    /**
     * Extends an already computed vanilla space check with virtual multipart hitboxes.
     */
    public static boolean noCollision(CollisionGetter world, Entity entity, AABB box, boolean vanillaResult) {
        return vanillaResult && !GeoMultipartServerHitHelper.hasMultipartCollision(world, entity, box);
    }

    /** Uses multipart collision for pose selection only for owners that explicitly enable it. */
    public static boolean noCollisionForPlayerPose(CollisionGetter world, Entity entity, AABB box) {
        return GeoMultipartServerHitHelper.isSpaceEmptyForPlayerPose(world, entity, box);
    }

    /**
     * Pose selection variant for the versions where the check lives on {@code Entity}: only players
     * select their pose against multipart collision there.
     *
     * @return the replacement result, or {@code null} to keep the vanilla space check
     */
    public static Boolean noCollisionForPose(Entity poseOwner, CollisionGetter world, Entity entity, AABB box) {
        if (!(poseOwner instanceof Player)) {
            return null;
        }

        return noCollisionForPlayerPose(world, entity, box);
    }

    /**
     * Keeps sneaking entities from walking off the edge of a multipart hitbox.
     */
    public static Vec3 backOffFromEdge(Entity entity, Vec3 movement) {
        return GeoMultipartServerHitHelper.clipMovementForMultipartSneaking(
                entity.level(), entity, entity.getBoundingBox(), movement);
    }

    /**
     * Runs multipart bookkeeping before the owner tick updates poses.
     */
    public static void tickStart(Entity entity) {
        if (entity instanceof GeoMultipartEntity multipart) {
            multipart.onMultipartTickStart();
        }
    }

    /**
     * Runs multipart bookkeeping after the owner tick updated poses.
     */
    public static void tickEnd(Entity entity) {
        if (entity instanceof GeoMultipartEntity multipart) {
            multipart.onMultipartTickEnd();
            if (entity.tickCount <= 1) {
                multipart.resetMultipartPreviousPartPositions();
            }
        }
    }

    /**
     * Runs {@link #tickStart} for owners that are not living entities.
     * <p>
     * Living owners are ticked from {@code LivingEntity#tick}, after their movement has run; entering
     * from {@code Entity#tick} instead would update poses before the owner has moved.
     */
    public static void tickStartNonLiving(Entity entity) {
        if (!(entity instanceof LivingEntity)) {
            tickStart(entity);
        }
    }

    /**
     * Runs {@link #tickEnd} for owners that are not living entities.
     */
    public static void tickEndNonLiving(Entity entity) {
        if (!(entity instanceof LivingEntity)) {
            tickEnd(entity);
        }
    }

    /**
     * Resolves damage onto the multipart hitbox that was actually hit.
     *
     * @return the replacement return value for {@code LivingEntity#hurt}, or empty to keep vanilla behaviour
     */
    public static Optional<Boolean> hurt(Entity entity, DamageSource source, float amount) {
        if (entity.level().isClientSide
                || GeoMultipartDamageDispatcher.isReentrant()
                || !(entity instanceof LivingEntity livingEntity)
                || !(entity instanceof GeoMultipartEntity)) {
            return Optional.empty();
        }

        return GeoMultipartDamageDispatcher.dispatch((Entity & GeoMultipartEntity) livingEntity, source, amount);
    }

    /**
     * Resolves a use interaction onto the multipart hitbox that was actually clicked.
     *
     * @return the replacement return value for {@code Entity#interact}, or empty to keep vanilla behaviour
     */
    public static Optional<InteractionResult> interact(Entity entity, Player player, InteractionHand hand) {
        if (!isInteractableMultipart(entity)) {
            return Optional.empty();
        }

        return GeoMultipartUseDispatcher.dispatch((Entity & GeoMultipartEntity) entity, player, hand);
    }

    /**
     * Resolves a positioned use interaction onto the multipart hitbox that was actually clicked.
     *
     * @return the replacement return value for {@code Entity#interactAt}, or empty to keep vanilla behaviour
     */
    public static Optional<InteractionResult> interactAt(Entity entity, Player player, Vec3 hitPos, InteractionHand hand) {
        if (!isInteractableMultipart(entity)) {
            return Optional.empty();
        }

        return GeoMultipartUseDispatcher.dispatch((Entity & GeoMultipartEntity) entity, player, hand, hitPos);
    }

    /**
     * Assigns runtime part ids once the owner entity id is known.
     */
    public static void assignPartIds(Entity entity, int entityId) {
        if (entity instanceof GeoMultipartEntity multipart) {
            multipart.assignMultipartPartIds(entityId);
        }
    }

    /**
     * Drops the multipart manager of a client-side entity that was removed.
     */
    public static void onClientRemoval(Entity entity) {
        if (entity instanceof GeoMultipartEntity multipart) {
            GeoMultipartManagerStore.remove(multipart);
        }
    }

    /**
     * Returns whether vanilla entity shoving between these two entities should be skipped because one of
     * them is a multipart owner the other is standing on, or one that never shoves.
     */
    public static boolean shouldSkipRootPush(Entity source, Entity target) {
        if (!(source instanceof GeoMultipartEntity) && !(target instanceof GeoMultipartEntity)) {
            return false;
        }

        return suppressesRootPush(source, target) || suppressesRootPush(target, source);
    }

    /**
     * Captures the attacker's swing strength for the duration of a melee attack.
     */
    public static void beginAttack(Player player) {
        GeoMultipartAttackStrength.begin(player);
    }

    /**
     * Releases the captured swing strength after a melee attack.
     */
    public static void endAttack() {
        GeoMultipartAttackStrength.end();
    }

    private static boolean suppressesRootPush(Entity owner, Entity other) {
        if (!(owner instanceof GeoMultipartEntity multipart)) {
            return false;
        }

        if (!multipart.canMultipartRootPushEntities(other)) {
            return true;
        }

        return GeoMultipartCollisionSolver.findSupportingPart(multipart, other, other.getBoundingBox()).isPresent();
    }

    private static boolean isInteractableMultipart(Entity entity) {
        return !GeoMultipartUseDispatcher.isReentrant()
                && entity instanceof LivingEntity
                && entity instanceof GeoMultipartEntity;
    }
}
