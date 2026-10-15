package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.animatable.GeoBoneTrackingAnimatable;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartPartManager;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartRuntimeCoordinator;
import dev.elifian.chaoslib.common.util.TrackingPlayerUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Extends a living entity with ChaosLib-managed virtual multipart hitboxes. */
@ChaosApi.Since("2.2.0")
public interface GeoMultipartEntity extends GeoBoneTrackingAnimatable {
    void registerMultipartParts(GeoMultipartPartRegistrar registrar);

    @SuppressWarnings("unchecked")
    default <T extends Entity & GeoMultipartEntity> GeoMultipartPartManager<T> getMultipartPartManager() {
        return GeoMultipartRuntimeCoordinator.getManager((T) this);
    }

    /** Writes this tick's server-side part poses; used when {@link #writesOwnMultipartPoses} is true. */
    default void writeMultipartPositions(GeoMultipartPositionWriter<?> writer) {
    }

    /** Geo model used to resolve automatic part voxel bounds. */
    ResourceLocation getMultipartModelResource();

    /** Stable id of the definition in the authoritative registry and the network cache. */
    default ResourceLocation getMultipartDefinitionId() {
        ResourceLocation model = this.getMultipartModelResource();
        if (model != null) {
            return model;
        }
        if ((Object) this instanceof Entity entity) {
            return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        }
        throw new IllegalStateException("Multipart definition owner is not an entity");
    }

    /** Animation JSON evaluated by the headless server runtime. */
    default ResourceLocation getMultipartAnimationResource() {
        return null;
    }

    /**
     * Whether part poses come from {@link #writeMultipartPositions}. Such owners are server-authoritative by
     * default and need no model resource.
     */
    default boolean writesOwnMultipartPoses() {
        return false;
    }

    /** Authority that produces collision poses. */
    default GeoMultipartPoseSource getMultipartPoseSource() {
        if (this.writesOwnMultipartPoses()) {
            return GeoMultipartPoseSource.SERVER;
        }
        return this.getMultipartModelResource() != null && this.getMultipartAnimationResource() != null
                ? GeoMultipartPoseSource.SERVER_ANIMATION
                : GeoMultipartPoseSource.CLIENT_VISUAL_ONLY;
    }

    /** Optional headless evaluator of server poses. */
    default GeoMultipartPoseProvider<?> getMultipartPoseProvider() {
        return null;
    }

    default List<? extends GeoEntityPart<?>> getMultipartParts() {
        return this.getMultipartPartManager().getParts();
    }

    /** Broad-phase box for targeted queries such as projectile candidate selection. */
    default AABB getMultipartBroadPhaseBoundingBox() {
        return GeoMultipartRuntimeCoordinator.getBroadPhaseBoundingBox(this);
    }

    /**
     * Whether the server keeps the chunks under the hitboxes loaded, plus about a second of travel ahead, so parts
     * never reach into unloaded terrain.
     */
    default boolean keepsMultipartChunksLoaded() {
        return true;
    }

    /** Pose of the part used by collision and broad-phase queries. */
    default GeoTrackedBonePose getMultipartCollisionPose(GeoEntityPart<?> part) {
        return GeoMultipartRuntimeCoordinator.getCollisionPose(this, part);
    }

    @Override
    default Set<String> getTrackedBones() {
        return this.getMultipartPartManager().getTrackedBones();
    }

    @Override
    default boolean requiresGpuBoneTrackingReadback() {
        return true;
    }

    @Override
    default int getGpuBoneTrackingReadbackIntervalTicks() {
        return 1;
    }

    @Override
    default void receiveTrackedBonePositions(Map<String, Vec3> positions) {
        GeoMultipartRuntimeCoordinator.receiveTrackedBonePositions(this, positions);
    }

    @Override
    default void receiveTrackedBonePoses(Map<String, GeoTrackedBonePose> poses) {
        GeoMultipartRuntimeCoordinator.receiveTrackedBonePoses(this, poses);
    }

    /** Called once the owner id is known, so parts get their runtime entity ids. */
    default void assignMultipartPartIds(int entityId) {
        GeoMultipartRuntimeCoordinator.assignPartIds(this, entityId);
    }

    default void syncMultipartPreviousPartPositions() {
        GeoMultipartRuntimeCoordinator.syncPreviousPartPositions(this);
    }

    /** Drops interpolation history after a teleport or other hard position reset. */
    default void resetMultipartPreviousPartPositions() {
        GeoMultipartRuntimeCoordinator.resetPreviousPartPositions(this);
    }

    default void tickMultipartPartPositions() {
        GeoMultipartRuntimeCoordinator.tickPartPositions(this);
    }

    default void onMultipartTickStart() {
        GeoMultipartRuntimeCoordinator.onTickStart(this);
    }

    default void onMultipartTickEnd() {
        GeoMultipartRuntimeCoordinator.onTickEnd(this);
    }

    /** Damage that landed on a part, forwarded to the owner. */
    default boolean damageMultipartPart(GeoEntityPart<?> part, DamageSource source, float amount) {
        if ((Object) this instanceof LivingEntity livingEntity) {
            return livingEntity.hurt(source, amount);
        }

        return false;
    }

    /** Use interaction on a part, forwarded to the owner. */
    default InteractionResult interactMultipartPart(GeoEntityPart<?> part, Player player, InteractionHand hand,
            Vec3 hitPos) {
        if ((Object) this instanceof Entity entity) {
            return entity.interactAt(player, hitPos, hand);
        }

        return InteractionResult.PASS;
    }

    /** Attack strength, 0..1 like vanilla, the attacker's swing needs before a melee hit lands on a part. */
    default float getMultipartMinAttackStrength() {
        return 0.9f;
    }

    /**
     * Whether parts collide at all. A dying living entity has no collision, like a vanilla corpse; overrides
     * should keep that rule.
     */
    default boolean hasMultipartCollisions() {
        if ((Object) this instanceof LivingEntity living && living.isDeadOrDying()) {
            return false;
        }
        return this.getMultipartPoseSource() != GeoMultipartPoseSource.CLIENT_VISUAL_ONLY;
    }


    default boolean hasMultipartCollision(GeoEntityPart<?> part) {
        return this.hasMultipartCollisions();
    }

    /**
     * A disabled part is invisible to collisions, targeting, projectiles and interactions: the cheapest switch for
     * hitboxes that exist only during some animations or phases.
     */
    default boolean isMultipartHitboxEnabled(GeoEntityPart<?> part) {
        return true;
    }

    default boolean canMultipartCollideWith(Entity other) {
        return this.hasMultipartCollisions();
    }

    default boolean canMultipartPartCollideWith(GeoEntityPart<?> part, Entity other) {
        return this.hasMultipartCollision(part) && this.canMultipartCollideWith(other);
    }

    /** Whether the entity may stand on the part; also drives sneak ledge protection on parts. */
    default boolean canMultipartPartSupport(GeoEntityPart<?> part, Entity other) {
        return this.canMultipartPartCollideWith(part, other);
    }

    /** Whether the part can be picked by crosshair or melee reach; independent of collisions. */
    default boolean canMultipartPartBeTargetedBy(GeoEntityPart<?> part, Entity picker) {
        return true;
    }

    default boolean canMultipartPartBeHitByProjectile(GeoEntityPart<?> part, Entity projectile) {
        return this.canMultipartPartCollideWith(part, projectile);
    }

    default boolean canMultipartPartBeDamagedBy(GeoEntityPart<?> part, DamageSource source, float amount) {
        return true;
    }

    default boolean canMultipartPartBeInteractedBy(GeoEntityPart<?> part, Player player, InteractionHand hand) {
        return true;
    }

    /** Whether an entity standing on the part moves with it. */
    default boolean canMultipartCarry(GeoEntityPart<?> part, Entity rider) {
        return this.canMultipartPartSupport(part, rider);
    }

    /**
     * Whether entities step onto parts like onto blocks. Disable it for parts that must act as hard ledges; walking
     * along a slope already stood on is not affected.
     */
    default boolean hasMultipartStepUp() {
        return true;
    }

    /** Step-up height onto the part, the entity's own {@link Entity#maxUpStep()} by default. */
    default GeoMultipartStepHeight getMultipartStepUpHeight(GeoEntityPart<?> part, Entity entity) {
        return GeoMultipartStepHeight.vanilla();
    }

    /**
     * Allows step-up only against the horizontal direction of the top surface normal, for one-way slopes. Off by
     * default, so a surface can be entered from every side.
     */
    default boolean restrictsMultipartStepUpDirection(GeoEntityPart<?> part, Entity entity) {
        return false;
    }

    /**
     * Whether parts may force a player into crouching or swimming pose when there is no standing room. Off by default
     * so angled parts block movement without shrinking the player's hitbox.
     */
    default boolean allowsMultipartForcedPlayerPose() {
        return false;
    }

    /**
     * Whether entities slide off surfaces steeper than {@link #getMultipartMaxStandableSlope}. Without it a rotated
     * bone gives footing on nearly vertical faces and lets players climb it.
     */
    default boolean hasMultipartSlopeSliding() {
        return true;
    }

    /** Steepest standable tilt in degrees: 0 holds only flat faces, 90 disables sliding. */
    default double getMultipartMaxStandableSlope() {
        return 45.0d;
    }

    /** Velocity added per tick while sliding down a steep part. */
    default double getMultipartSlopeSlideAcceleration() {
        return 0.08d;
    }

    /** Maximum sliding speed along a steep part. */
    default double getMultipartMaxSlopeSlideSpeed() {
        return 0.35d;
    }

    /**
     * Whether an entity deep inside a part is freed from it, like vanilla frees an entity from a block placed around
     * it. Independent of {@link #getMultipartPushBehaviour}; when off, a trapped entity waits for the part to move.
     */
    default boolean freesStuckMultipartEntities(Entity entity) {
        return true;
    }

    /**
     * Whether the owner's own vanilla hitbox may shove the entity. Entities standing on a part are never shoved, like
     * a boat does not shove its passenger, and parts with {@link GeoMultipartPushBehaviour#NONE} shove nothing.
     */
    default boolean canMultipartRootPushEntities(Entity other) {
        return this.getMultipartPushBehaviour(null, other) != GeoMultipartPushBehaviour.NONE;
    }

    /**
     * Reaction of a part to an overlapping entity, a horizontal impulse like vanilla entities by default. Entities
     * standing on a part are placed on its surface regardless.
     *
     * @param part the part, or null for the owner's own vanilla hitbox
     */
    default GeoMultipartPushBehaviour getMultipartPushBehaviour(GeoEntityPart<?> part, Entity entity) {
        return GeoMultipartPushBehaviour.VANILLA;
    }

    /**
     * Push-out distance per tick from an overlapping part; vanilla uses 0.1-0.3 for blocks. A part moving faster
     * pushes the entity out over several ticks instead of teleporting it.
     */
    default double getMultipartMaxPushOutPerTick(Entity entity) {
        return 0.1d;
    }

    /** Velocity given to an entity pushed out of a part; vanilla Entity.push uses 0.05. */
    default double getMultipartPushImpulse(Entity entity) {
        return 0.05d;
    }

    /** Distance within which a visual-only owner keeps rendering outside the frustum. */
    default double getMultipartForcedRenderDistance() {
        return 16.0d;
    }

    default boolean blocksMultipartNavigation(GeoEntityPart<?> part) {
        return this.hasMultipartCollision(part);
    }

    /** Reach used to find the part a melee attacker hit. */
    default double getMultipartMeleeSearchRange(LivingEntity attacker) {
        return attacker instanceof Player ? 6.0d : 4.0d;
    }

    /** Reach used to find the part a player used. */
    default double getMultipartUseSearchRange(Player player) {
        return 6.0d;
    }

    /** Whether F3+B shows the owner hitbox. */
    default boolean shouldRenderRootDebugHitbox() {
        return true;
    }

    /** Whether F3+B shows the part. */
    default boolean shouldRenderMultipartDebugHitbox(GeoEntityPart<?> part) {
        return this.shouldRenderMultipartDebugHitbox(part.getTrackedBoneName());
    }

    /** Whether F3+B shows the part bound to the tracked bone. */
    default boolean shouldRenderMultipartDebugHitbox(String trackedBoneName) {
        return true;
    }

    /** ARGB colour of the part in F3+B. */
    default int getMultipartDebugHitboxColor(GeoEntityPart<?> part) {
        return this.getMultipartDebugHitboxColor(part.getTrackedBoneName());
    }

    /** ARGB colour in F3+B of the part bound to the tracked bone. */
    default int getMultipartDebugHitboxColor(String trackedBoneName) {
        return 0xFF00FF00;
    }

    /**
     * Minimum ticks between server pose snapshots, 1 by default: clients predict collisions against these poses and
     * a coarser interval leaves the collision rig visibly behind the model.
     */
    default int getMultipartSyncIntervalTicks() {
        return 1;
    }

    /** Snapshot interval for players further away than {@link #getMultipartReducedUpdateDistanceSquared()}. */
    default int getMultipartReducedSyncIntervalTicks() {
        return 4;
    }

    /**
     * Position change that triggers a sync, 0 by default because a carried entity needs every move of its support.
     * Owners whose parts never carry entities may raise it to save traffic.
     */
    default double getMultipartSyncPositionThreshold() {
        return 0.0d;
    }

    /** Ticks after which a sync is sent even without changes. */
    default int getMultipartForcedSyncIntervalTicks() {
        return 20;
    }

    /** Rotations whose quaternion dot with the last sent one is above this are not synced. */
    default float getMultipartSyncRotationThresholdDot() {
        return 0.9998f;
    }

    /**
     * Client interpolation delay of pose snapshots in ticks. Each tick of it delays the collision rig behind the
     * model, but below the real network latency plus jitter the client has no snapshot pair to interpolate and the
     * pose freezes, then jumps. The default of 4 ticks (200 ms) fits inside the 8-snapshot (400 ms) client buffer.
     */
    default double getMultipartInterpolationDelayTicks() {
        return 4.0d;
    }

    /**
     * Ticks an entity keeps riding a part after the support check loses it. A part swinging faster than the entity
     * follows loses the probe for a tick or two; without this grace the entity falls through it.
     */
    default int getMultipartCarryGraceTicks() {
        return 5;
    }

    /**
     * Yaw in degrees of the retained model around the vertical axis: 180 - body yaw like vanilla living renderers.
     * Projectiles whose yRot follows atan2(dx, dz) return getViewYRot(partialTick) instead.
     */
    default float getMultipartRenderYawDegrees(float partialTick) {
        Entity self = (Entity) this;
        return 180.0f - (self instanceof LivingEntity living
                ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot)
                : self.getViewYRot(partialTick));
    }

    /**
     * Pitch in degrees of the whole rig around its body axis, positive nose down like vanilla. The headless pose
     * runtime applies it to the model root, so an owner that also pitches its rendered model in
     * GeoEntityRenderer.rotateEntity keeps hitboxes and model together.
     */
    default float getMultipartRootPitchDegrees() {
        return 0.0f;
    }

    /** Movement below which a server-side part pose is not updated. */
    default double getMultipartServerPosePositionThreshold() {
        return 1.0d / 1024.0d;
    }

    /** Quaternion dot below which a server-side part rotation counts as changed. */
    default float getMultipartServerPoseRotationThresholdDot() {
        return 0.9999995f;
    }

    /** Squared distance from every tracking player beyond which updates are throttled. */
    default double getMultipartReducedUpdateDistanceSquared() {
        return 32.0d * 32.0d;
    }

    /** Update interval in ticks while throttled. */
    default int getMultipartReducedUpdateIntervalTicks() {
        return 2;
    }

    /** Extra margin of the projectile search against parts. */
    default double getMultipartProjectileSearchMargin() {
        return 4.0d;
    }

    default List<ServerPlayer> getMultipartTrackingPlayers(ServerLevel serverWorld) {
        if (!((Object) this instanceof Entity entity)) {
            return List.of();
        }

        return TrackingPlayerUtil.getChunkTrackingPlayers(entity, serverWorld);
    }

    /** Whether parts keep updating while no player tracks the owner. */
    default boolean shouldTickMultipartServerUntracked() {
        return false;
    }

    default boolean shouldTickMultipartServerNow(ServerLevel serverWorld) {
        if (!((Object) this instanceof Entity entity)) {
            return false;
        }

        List<ServerPlayer> trackingPlayers = this.getMultipartTrackingPlayers(serverWorld);
        if (trackingPlayers.isEmpty()) {
            return this.shouldTickMultipartServerUntracked();
        }

        if (this.shouldForceMultipartFullUpdates(serverWorld, trackingPlayers)) {
            return true;
        }

        double reducedDistanceSquared = this.getMultipartReducedUpdateDistanceSquared();
        for (ServerPlayer player : trackingPlayers) {
            if (player.distanceToSqr(entity) <= reducedDistanceSquared) {
                return true;
            }
        }

        int interval = this.getMultipartReducedUpdateIntervalTicks();
        return interval <= 1 || entity.tickCount % interval == 0;
    }

    /** Keeps full-rate updates regardless of how far the tracking players are. */
    default boolean shouldForceMultipartFullUpdates(ServerLevel serverWorld, List<ServerPlayer> trackingPlayers) {
        if ((Object) this instanceof LivingEntity livingEntity) {
            return livingEntity.hurtTime > 0 || livingEntity.getLastHurtByMob() != null;
        }

        return false;
    }
}
