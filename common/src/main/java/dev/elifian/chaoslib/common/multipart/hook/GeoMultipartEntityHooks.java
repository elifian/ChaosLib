package dev.elifian.chaoslib.common.multipart.hook;

import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxes;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosEntityHitboxes;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosHitboxShape;
import dev.elifian.chaoslib.common.locomotion.GeoWalkerRuntime;
import dev.elifian.chaoslib.common.multipart.collision.GeoMultipartCollisionShapes;
import dev.elifian.chaoslib.common.multipart.collision.GeoMultipartCollisionSolver;
import dev.elifian.chaoslib.common.multipart.collision.GeoOrientedVoxelShape;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartAttackStrength;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartDamageDispatcher;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartServerHitHelper;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartUseDispatcher;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartChunkTickets;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartManagerStore;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class GeoMultipartEntityHooks {
    private GeoMultipartEntityHooks() {
    }

    public static Vec3 collide(CollisionGetter world, Entity entity, AABB box, Vec3 resolvedMovement) {
        if (isServerDriven(entity)) return resolvedMovement;
        return GeoMultipartServerHitHelper.adjustMovementForMultipartCollisions(world, entity, box, resolvedMovement);
    }

    public static List<VoxelShape> collectCollisionShapes(Entity entity, AABB searchBox, List<VoxelShape> vanillaShapes) {
        if (isServerDriven(entity)) return ChaosBlockHitboxes.appendCollisionShapes(entity.level(), entity, searchBox, vanillaShapes);
        return GeoMultipartCollisionShapes.appendCollisionShapes(entity.level(), entity, searchBox, vanillaShapes);
    }

    // For collideBoundingBox callers outside the vanilla collide body (Alex's Caves replaces collide); a list that came through that body already holds the shapes.
    public static List<VoxelShape> collectMissingCollisionShapes(@Nullable Entity entity, AABB searchBox, List<VoxelShape> shapes) {
        if (entity == null || containsChaosShape(shapes)) return shapes;
        return collectCollisionShapes(entity, searchBox, shapes);
    }

    private static boolean containsChaosShape(List<VoxelShape> shapes) {
        for (VoxelShape shape : shapes) {
            if (shape instanceof GeoOrientedVoxelShape || shape instanceof ChaosHitboxShape) return true;
        }
        return false;
    }

    private static boolean isServerDriven(Entity entity) {
        return entity.level().isClientSide() && !entity.isControlledByLocalInstance();
    }

    public static List<VoxelShape> filterVanillaStepHeightShapes(List<VoxelShape> shapes) {
        int firstOriented = -1;
        for (int index = 0; index < shapes.size(); index++) {
            if (shapes.get(index) instanceof GeoOrientedVoxelShape) {
                firstOriented = index;
                break;
            }
        }
        if (firstOriented < 0) return shapes;

        ArrayList<VoxelShape> filtered = new ArrayList<>(shapes.size() - 1);
        filtered.addAll(shapes.subList(0, firstOriented));
        for (int index = firstOriented + 1; index < shapes.size(); index++) {
            VoxelShape shape = shapes.get(index);
            if (!(shape instanceof GeoOrientedVoxelShape)) filtered.add(shape);
        }
        return filtered;
    }

    public static Vec3 resolveSlopeAscent(Entity entity, Vec3 desiredMovement, Vec3 resolvedMovement) {
        if (isServerDriven(entity) || GeoMultipartManagerStore.index(entity.level()) == null) return resolvedMovement;
        return GeoMultipartCollisionSolver.resolveSlopeAscent(entity, desiredMovement, resolvedMovement);
    }

    public static boolean noCollision(CollisionGetter world, Entity entity, AABB box) {
        return GeoMultipartServerHitHelper.isSpaceEmptyIncludingMultipart(world, entity, box) && (!(world instanceof Level level) || !ChaosBlockHitboxes.isOccupied(level, box));
    }

    public static boolean noCollision(CollisionGetter world, Entity entity, AABB box, boolean vanillaResult) {
        return vanillaResult && !GeoMultipartServerHitHelper.hasMultipartCollision(world, entity, box) && (!(world instanceof Level level) || !ChaosBlockHitboxes.isOccupied(level, box));
    }

    public static boolean noCollisionForPlayerPose(CollisionGetter world, Entity entity, AABB box) {
        return GeoMultipartServerHitHelper.isSpaceEmptyForPlayerPose(world, entity, box);
    }

    public static Boolean noCollisionForPose(Entity poseOwner, CollisionGetter world, Entity entity, AABB box) {
        if (!(poseOwner instanceof Player)) return null;

        return noCollisionForPlayerPose(world, entity, box);
    }

    public static Vec3 backOffFromEdge(Entity entity, Vec3 movement) {
        return GeoMultipartServerHitHelper.clipMovementForMultipartSneaking(entity.level(), entity, entity.getBoundingBox(), movement);
    }

    public static void tickStart(Entity entity) {
        if (entity instanceof GeoMultipartEntity multipart) multipart.onMultipartTickStart();
        ChaosBlockHitboxes.carry(entity);
        ChaosEntityHitboxes.tick(entity);
    }

    public static void tickEnd(Entity entity) {
        GeoWalkerRuntime.tick(entity);
        if (entity instanceof GeoMultipartEntity multipart) {
            multipart.onMultipartTickEnd();
            GeoMultipartChunkTickets.tick(entity, multipart);
            if (entity.tickCount <= 1) multipart.resetMultipartPreviousPartPositions();
        }
    }

    public static void tickStartNonLiving(Entity entity) {
        if (!(entity instanceof LivingEntity)) tickStart(entity);
    }

    public static void tickEndNonLiving(Entity entity) {
        if (!(entity instanceof LivingEntity)) tickEnd(entity);
    }

    public static Optional<Boolean> hurt(Entity entity, DamageSource source, float amount) {
        if (entity.level().isClientSide() || GeoMultipartDamageDispatcher.isReentrant() || !(entity instanceof LivingEntity livingEntity) || !(entity instanceof GeoMultipartEntity)) {
            return Optional.empty();
        }

        return GeoMultipartDamageDispatcher.dispatch((Entity & GeoMultipartEntity) livingEntity, source, amount);
    }

    public static Optional<InteractionResult> interact(Entity entity, Player player, InteractionHand hand) {
        if (!isInteractableMultipart(entity)) return Optional.empty();

        return GeoMultipartUseDispatcher.dispatch((Entity & GeoMultipartEntity) entity, player, hand);
    }

    public static Optional<InteractionResult> interactAt(Entity entity, Player player, Vec3 hitPos, InteractionHand hand) {
        if (!isInteractableMultipart(entity)) return Optional.empty();

        return GeoMultipartUseDispatcher.dispatch((Entity & GeoMultipartEntity) entity, player, hand, hitPos);
    }

    public static void assignPartIds(Entity entity, int entityId) {
        if (entity instanceof GeoMultipartEntity multipart) multipart.assignMultipartPartIds(entityId);
    }

    public static void onRemoved(Entity entity) {
        if (entity instanceof GeoMultipartEntity) GeoMultipartManagerStore.remove(entity);
    }

    public static void onMoved(Entity entity, double x, double y, double z) {
        if (entity instanceof GeoMultipartEntity) GeoMultipartManagerStore.moved(entity, x, y, z);
    }

    public static boolean shouldSkipRootPush(Entity source, Entity target) {
        if (!(source instanceof GeoMultipartEntity) && !(target instanceof GeoMultipartEntity)) return false;

        return suppressesRootPush(source, target) || suppressesRootPush(target, source);
    }

    public static void beginAttack(Player player) {
        GeoMultipartAttackStrength.begin(player);
    }

    public static void endAttack() {
        GeoMultipartAttackStrength.end();
    }

    private static boolean suppressesRootPush(Entity owner, Entity other) {
        if (!(owner instanceof GeoMultipartEntity multipart)) return false;

        if (!multipart.canMultipartRootPushEntities(other)) return true;

        return GeoMultipartCollisionSolver.findSupportingPart(multipart, other, other.getBoundingBox()).isPresent();
    }

    private static boolean isInteractableMultipart(Entity entity) {
        return !GeoMultipartUseDispatcher.isReentrant() && entity instanceof LivingEntity && entity instanceof GeoMultipartEntity;
    }
}
