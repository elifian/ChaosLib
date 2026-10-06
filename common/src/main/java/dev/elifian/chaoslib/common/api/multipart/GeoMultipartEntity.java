package dev.elifian.chaoslib.common.api.multipart;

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
public interface GeoMultipartEntity extends GeoBoneTrackingAnimatable {
    /**
     * Registers multipart hitboxes for this entity.
     */
    void registerMultipartParts(GeoMultipartPartRegistrar registrar);

    /**
     * Returns the multipart manager that owns all registered parts for this entity.
     */
    @SuppressWarnings("unchecked")
    default <T extends Entity & GeoMultipartEntity> GeoMultipartPartManager<T> getMultipartPartManager() {
        return GeoMultipartRuntimeCoordinator.getManager((T) this);
    }

    /**
     * Writes server-side multipart poses for the current tick.
     */
    default void writeMultipartPositions(GeoMultipartPositionWriter<?> writer) {
    }

    /**
     * Returns the geo model resource used to resolve automatic multipart voxel bounds.
     */
    ResourceLocation getMultipartModelResource();

    /** Stable id used by the authoritative definition registry and network cache. */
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

    /** Returns the animation JSON evaluated by the headless server runtime. */
    default ResourceLocation getMultipartAnimationResource() {
        return null;
    }

    /**
     * Returns whether this owner writes deterministic part poses in {@link #writeMultipartPositions}.
     * Such owners are server-authoritative by default and need no model resource.
     */
    default boolean writesOwnMultipartPoses() {
        return false;
    }

    /** Returns the authority that produces collision poses. */
    default GeoMultipartPoseSource getMultipartPoseSource() {
        if (this.writesOwnMultipartPoses()) {
            return GeoMultipartPoseSource.SERVER;
        }
        return this.getMultipartModelResource() != null && this.getMultipartAnimationResource() != null
                ? GeoMultipartPoseSource.SERVER_ANIMATION
                : GeoMultipartPoseSource.CLIENT_VISUAL_ONLY;
    }

    /** Returns an optional headless evaluator for server poses. */
    default GeoMultipartPoseProvider<?> getMultipartPoseProvider() {
        return null;
    }

    /**
     * Returns the current virtual multipart hitboxes for this owner.
     */
    default List<? extends GeoEntityPart<?>> getMultipartParts() {
        return this.getMultipartPartManager().getParts();
    }

    /**
     * Returns the broad-phase AABB used by targeted multipart systems such as projectile candidate selection.
     */
    default AABB getMultipartBroadPhaseBoundingBox() {
        return GeoMultipartRuntimeCoordinator.getBroadPhaseBoundingBox(this);
    }

    /**
     * Returns the pose that should be used for collision and broad-phase queries for the given part.
     */
    default GeoTrackedBonePose getMultipartCollisionPose(GeoEntityPart<?> part) {
        return GeoMultipartRuntimeCoordinator.getCollisionPose(this, part);
    }

    /**
     * Returns the tracked bone names exposed for synchronization and bone-world queries.
     */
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

    /**
     * Applies tracked bone positions received from a sync source.
     */
    @Override
    default void receiveTrackedBonePositions(Map<String, Vec3> positions) {
        GeoMultipartRuntimeCoordinator.receiveTrackedBonePositions(this, positions);
    }

    /**
     * Applies tracked bone poses received from a sync source.
     */
    @Override
    default void receiveTrackedBonePoses(Map<String, GeoTrackedBonePose> poses) {
        GeoMultipartRuntimeCoordinator.receiveTrackedBonePoses(this, poses);
    }

    /**
     * Assigns runtime entity ids to multipart parts after the owner id is known.
     */
    default void assignMultipartPartIds(int entityId) {
        GeoMultipartRuntimeCoordinator.assignPartIds(this, entityId);
    }

    /**
     * Copies the current part state into the previous tick state.
     */
    default void syncMultipartPreviousPartPositions() {
        GeoMultipartRuntimeCoordinator.syncPreviousPartPositions(this);
    }

    /**
     * Resets previous tick state after teleports or hard position resets.
     */
    default void resetMultipartPreviousPartPositions() {
        GeoMultipartRuntimeCoordinator.resetPreviousPartPositions(this);
    }

    /**
     * Recomputes multipart poses for the current tick.
     */
    default void tickMultipartPartPositions() {
        GeoMultipartRuntimeCoordinator.tickPartPositions(this);
    }

    /**
     * Executes multipart bookkeeping before the owner tick updates poses.
     */
    default void onMultipartTickStart() {
        GeoMultipartRuntimeCoordinator.onTickStart(this);
    }

    /**
     * Executes multipart bookkeeping after the owner tick updates poses.
     */
    default void onMultipartTickEnd() {
        GeoMultipartRuntimeCoordinator.onTickEnd(this);
    }

    /**
     * Handles damage forwarded from a multipart hitbox to the owner entity.
     */
    default boolean damageMultipartPart(GeoEntityPart<?> part, DamageSource source, float amount) {
        if ((Object) this instanceof LivingEntity livingEntity) {
            return livingEntity.hurt(source, amount);
        }

        return false;
    }

    /**
     * Handles use interactions forwarded from a multipart hitbox to the owner entity.
     */
    default InteractionResult interactMultipartPart(GeoEntityPart<?> part, Player player, InteractionHand hand, Vec3 hitPos) {
        if ((Object) this instanceof Entity entity) {
            return entity.interactAt(player, hitPos, hand);
        }

        return InteractionResult.PASS;
    }

    /**
     * Returns how far the attacker's swing must have recovered before a melee hit is allowed to land
     * on a multipart hitbox, on vanilla's 0..1 attack strength scale.
     */
    default float getMultipartMinAttackStrength() {
        return 0.9f;
    }

    /**
     * Returns whether virtual multipart parts should contribute collision shapes. A dying living entity
     * (0 health, lying on its side until removed) has none, like a vanilla corpse; an override replacing this
     * default should keep that rule.
     */
    default boolean hasMultipartCollisions() {
        if ((Object) this instanceof LivingEntity living && living.isDeadOrDying()) {
            return false;
        }
        return this.getMultipartPoseSource() != GeoMultipartPoseSource.CLIENT_VISUAL_ONLY;
    }


    /**
     * Returns whether the given multipart part should contribute a collision shape.
     */
    default boolean hasMultipartCollision(GeoEntityPart<?> part) {
        return this.hasMultipartCollisions();
    }

    /**
     * Returns whether the given multipart hitbox participates in any query at all.
     * <p>
     * A disabled part is invisible to collisions, targeting, projectiles and interactions, which makes
     * this the cheapest switch for hitboxes that only exist during certain animations or phases.
     */
    default boolean isMultipartHitboxEnabled(GeoEntityPart<?> part) {
        return true;
    }

    /**
     * Returns whether multipart hitboxes may block the given entity at all.
     */
    default boolean canMultipartCollideWith(Entity other) {
        return this.hasMultipartCollisions();
    }

    /**
     * Returns whether the given multipart hitbox may block the given entity.
     */
    default boolean canMultipartPartCollideWith(GeoEntityPart<?> part, Entity other) {
        return this.hasMultipartCollision(part) && this.canMultipartCollideWith(other);
    }

    /**
     * Returns whether the given entity may stand on the given multipart hitbox, which also drives sneak
     * ledge protection on top of multipart parts.
     */
    default boolean canMultipartPartSupport(GeoEntityPart<?> part, Entity other) {
        return this.canMultipartPartCollideWith(part, other);
    }

    /**
     * Returns whether the given multipart hitbox can be picked by the given entity's crosshair or melee
     * reach. Independent of collisions, so non-solid parts stay clickable.
     */
    default boolean canMultipartPartBeTargetedBy(GeoEntityPart<?> part, Entity picker) {
        return true;
    }

    /**
     * Returns whether the given multipart hitbox can be hit by the given projectile.
     */
    default boolean canMultipartPartBeHitByProjectile(GeoEntityPart<?> part, Entity projectile) {
        return this.canMultipartPartCollideWith(part, projectile);
    }

    /**
     * Returns whether damage resolved onto the given multipart hitbox may be forwarded to the owner.
     */
    default boolean canMultipartPartBeDamagedBy(GeoEntityPart<?> part, DamageSource source, float amount) {
        return true;
    }

    /**
     * Returns whether the given player may use the given multipart hitbox.
     */
    default boolean canMultipartPartBeInteractedBy(GeoEntityPart<?> part, Player player, InteractionHand hand) {
        return true;
    }

    /**
     * Returns whether an entity standing on the given multipart hitbox is carried along when the bone moves.
     */
    default boolean canMultipartCarry(GeoEntityPart<?> part, Entity rider) {
        return this.canMultipartPartSupport(part, rider);
    }

    /**
     * Returns whether entities may automatically step onto multipart hitboxes using their vanilla
     * {@link Entity#maxUpStep()} height. Disable this when multipart parts must behave as hard ledges;
     * smooth movement along already occupied standable slopes is controlled separately.
     */
    default boolean hasMultipartStepUp() {
        return true;
    }

    /**
     * Returns the maximum height the given entity may step onto this part. The default preserves
     * {@link Entity#maxUpStep()}; alternatives can use a percentage of the entity hitbox or an exact
     * voxel count.
     */
    default GeoMultipartStepHeight getMultipartStepUpHeight(GeoEntityPart<?> part, Entity entity) {
        return GeoMultipartStepHeight.vanilla();
    }

    /**
     * Returns whether obstacle step-up is allowed only against the horizontal component of the top
     * surface normal. Disabled by default, allowing the same standable surface to be entered from every
     * horizontal side. Enable it for one-way sloped geometry.
     */
    default boolean restrictsMultipartStepUpDirection(GeoEntityPart<?> part, Entity entity) {
        return false;
    }

    /**
     * Returns whether this owner's multipart hitboxes may force a player into crouching or swimming
     * pose when there is not enough standing room. Disabled by default: angled virtual geometry should
     * block movement without unexpectedly shrinking the player's collision box.
     */
    default boolean allowsMultipartForcedPlayerPose() {
        return false;
    }

    /**
     * Returns whether entities slide off multipart hitbox surfaces that are steeper than
     * {@link #getMultipartMaxStandableSlope}.
     * <p>
     * Without this an entity can stand on a nearly vertical face - a rotated bone offers footing a block
     * never would, which both looks wrong and lets players climb geometry that was never meant to be
     * climbed.
     */
    default boolean hasMultipartSlopeSliding() {
        return true;
    }

    /**
     * Returns the steepest surface tilt, in degrees, an entity can still stand on. 0 means only perfectly
     * flat faces hold, 90 disables sliding as surely as {@link #hasMultipartSlopeSliding} does.
     */
    default double getMultipartMaxStandableSlope() {
        return 45.0d;
    }

    /**
     * Returns the velocity added per tick to an entity sliding down a steep hitbox.
     */
    default double getMultipartSlopeSlideAcceleration() {
        return 0.08d;
    }

    /**
     * Returns the terminal speed along a steep multipart surface.
     */
    default double getMultipartMaxSlopeSlideSpeed() {
        return 0.35d;
    }

    /**
     * Returns whether an entity that ended up deep inside a multipart hitbox is freed from it.
     * <p>
     * This is independent of {@link #getMultipartPushBehaviour}: an owner that never shoves anything
     * still frees entities a bone closed around, the way vanilla always frees an entity a block appeared
     * around. Turning it off means a trapped entity waits for the hitbox to move away.
     */
    default boolean freesStuckMultipartEntities(Entity entity) {
        return true;
    }

    /**
     * Returns whether the owner's own vanilla hitbox may shove the given entity around.
     * <p>
     * Entities resting on one of this owner's parts are never shoved by it, the same way a boat does not
     * shove its passenger. Owners whose parts declare {@link GeoMultipartPushBehaviour#NONE} do not shove
     * anything at all, so an entity can stand on them like it stands on a block.
     */
    default boolean canMultipartRootPushEntities(Entity other) {
        return this.getMultipartPushBehaviour(null, other) != GeoMultipartPushBehaviour.NONE;
    }

    /**
     * Returns how the given multipart hitbox reacts to an entity that ended up overlapping it.
     * <p>
     * Defaults to vanilla entity behaviour: a horizontal impulse and nothing else. Standing on a part is
     * never affected by this - an entity resting on a hitbox is placed on its surface regardless, so it
     * can walk and jump on parts.
     *
     * @param part hitbox being resolved, or {@code null} when the question is about the owner's own
     *             vanilla hitbox rather than a single part
     */
    default GeoMultipartPushBehaviour getMultipartPushBehaviour(GeoEntityPart<?> part, Entity entity) {
        return GeoMultipartPushBehaviour.VANILLA;
    }

    /**
     * Returns how far an entity may be pushed out of an overlapping multipart hitbox per tick.
     * <p>
     * Vanilla resolves the same situation for blocks at 0.1-0.3 per tick in
     * {@code Entity#moveTowardsClosestSpace}; a hitbox that animates faster than this pushes the entity
     * out over several ticks instead of teleporting it.
     */
    default double getMultipartMaxPushOutPerTick(Entity entity) {
        return 0.1d;
    }

    /**
     * Returns the velocity added to an entity pushed out of a multipart hitbox, on vanilla's
     * {@code Entity#push} scale of 0.05.
     */
    default double getMultipartPushImpulse(Entity entity) {
        return 0.05d;
    }

    /**
     * Returns the distance within which a visual-only owner keeps being rendered outside the frustum.
     * Authoritative collision poses do not depend on this setting.
     */
    default double getMultipartForcedRenderDistance() {
        return 16.0d;
    }

    /**
     * Returns whether the given multipart hitbox blocks mob pathfinding.
     */
    default boolean blocksMultipartNavigation(GeoEntityPart<?> part) {
        return this.hasMultipartCollision(part);
    }

    /**
     * Returns the reach used when resolving which multipart hitbox a melee attacker hit.
     */
    default double getMultipartMeleeSearchRange(LivingEntity attacker) {
        return attacker instanceof Player ? 6.0d : 4.0d;
    }

    /**
     * Returns the reach used when resolving which multipart hitbox a player interacted with.
     */
    default double getMultipartUseSearchRange(Player player) {
        return 6.0d;
    }

    /**
     * Returns whether the owner hitbox should be shown in the F3+B debug renderer.
     */
    default boolean shouldRenderRootDebugHitbox() {
        return true;
    }

    /**
     * Returns whether the given multipart hitbox should be shown in the F3+B debug renderer.
     */
    default boolean shouldRenderMultipartDebugHitbox(GeoEntityPart<?> part) {
        return this.shouldRenderMultipartDebugHitbox(part.getTrackedBoneName());
    }

    /**
     * Returns whether the multipart hitbox bound to the given tracked bone id should be shown in F3+B.
     */
    default boolean shouldRenderMultipartDebugHitbox(String trackedBoneName) {
        return true;
    }

    /**
     * Returns the ARGB color used for the given multipart hitbox in the F3+B debug renderer.
     */
    default int getMultipartDebugHitboxColor(GeoEntityPart<?> part) {
        return this.getMultipartDebugHitboxColor(part.getTrackedBoneName());
    }

    /**
     * Returns the ARGB color used for the multipart hitbox bound to the given tracked bone id in F3+B.
     */
    default int getMultipartDebugHitboxColor(String trackedBoneName) {
        return 0xFF00FF00;
    }

    /**
     * Returns the minimum number of ticks between server multipart snapshots. Every tick by default:
     * the client predicts collisions against these poses, and a coarser interval leaves the collision
     * rig visibly behind the drawn model.
     */
    default int getMultipartSyncIntervalTicks() {
        return 1;
    }

    /**
     * Returns the minimum number of ticks between snapshots sent to a player further away than
     * {@link #getMultipartReducedUpdateDistanceSquared()}.
     */
    default int getMultipartReducedSyncIntervalTicks() {
        return 4;
    }

    /**
     * Returns the minimum position delta required to trigger multipart sync.
     * <p>
     * Exact position sync is the safe default because a carried entity must receive every translation
     * of its supporting part. Owners whose parts are never used as moving support may override this
     * with a small positive threshold to reduce network traffic.
     */
    default double getMultipartSyncPositionThreshold() {
        return 0.0d;
    }

    /**
     * Returns the maximum number of ticks before a multipart sync is forced.
     */
    default int getMultipartForcedSyncIntervalTicks() {
        return 20;
    }

    /**
     * Returns the quaternion dot threshold used to skip small rotation sync changes.
     */
    default float getMultipartSyncRotationThresholdDot() {
        return 0.9998f;
    }

    /**
     * Returns the client interpolation delay for authoritative pose snapshots, in ticks. Every tick of it is
     * a tick the collision rig lags the model, but the buffered sampler in {@code GeoMultipartClientPoseStore}
     * only finds a real {@code before}/{@code after} pair to interpolate between - smooth motion - when this
     * delay exceeds the actual end-to-end latency (network plus scheduling jitter) between a snapshot being
     * sent and the client being able to use it. Set it any lower and every sample degrades to holding the
     * newest received frame outright: a single delayed or coalesced packet freezes the pose for a full tick,
     * then the next packet(s) snap it forward by more than one tick's worth of motion to catch up - visibly
     * jerky, and lagging the model by the real latency instead of by this configured delay. The default
     * budgets 4 ticks (200 ms), comfortably inside the 8-frame (400 ms) snapshot buffer this store retains,
     * to absorb typical latency and jitter without that failure mode.
     */
    default double getMultipartInterpolationDelayTicks() {
        return 4.0d;
    }

    /**
     * Returns how many ticks an entity keeps riding a part after the support check stops finding it.
     * <p>
     * A part that swings faster than the entity can follow loses the support probe for a tick or two.
     * Without this grace the entity is dropped mid-swing and falls through the part it stood on.
     */
    default int getMultipartCarryGraceTicks() {
        return 5;
    }

    /**
     * Returns the pitch, in degrees, that the whole rig is tilted by around its body axis.
     * <p>
     * The headless pose runtime applies it to the model root, so an owner that also pitches its rendered
     * model - by overriding {@code GeoEntityRenderer#rotateEntity} - keeps hitboxes and model together.
     * Positive values point the nose down, matching vanilla entity pitch.
     */
    /**
     * Yaw in degrees applied to the retained model around the vertical axis. The default turns the model
     * with the body like vanilla living renderers ({@code 180 - bodyYaw}); projectiles whose {@code yRot}
     * follows {@code atan2(dx, dz)} return {@code getViewYRot(partialTick)} instead.
     */
    default float getMultipartRenderYawDegrees(float partialTick) {
        Entity self = (Entity) this;
        return 180.0f - (self instanceof LivingEntity living
                ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot)
                : self.getViewYRot(partialTick));
    }

    default float getMultipartRootPitchDegrees() {
        return 0.0f;
    }

    /**
     * Returns the minimum movement delta required before a server-side part pose is updated.
     */
    default double getMultipartServerPosePositionThreshold() {
        return 1.0d / 1024.0d;
    }

    /**
     * Returns the quaternion dot threshold below which a server-side part rotation is considered changed.
     */
    default float getMultipartServerPoseRotationThresholdDot() {
        return 0.9999995f;
    }

    /**
     * Returns the minimum distance from a tracking player at which multipart updates may be throttled.
     */
    default double getMultipartReducedUpdateDistanceSquared() {
        return 32.0d * 32.0d;
    }

    /**
     * Returns the tick interval used for throttled multipart updates when all tracking players are far away.
     */
    default int getMultipartReducedUpdateIntervalTicks() {
        return 2;
    }

    /**
     * Returns the extra margin used when searching projectile collisions against virtual multipart hitboxes.
     */
    default double getMultipartProjectileSearchMargin() {
        return 4.0d;
    }

    /**
     * Returns players currently tracking the chunk that contains this multipart entity.
     */
    default List<ServerPlayer> getMultipartTrackingPlayers(ServerLevel serverWorld) {
        if (!((Object) this instanceof Entity entity)) {
            return List.of();
        }

        return TrackingPlayerUtil.getChunkTrackingPlayers(entity, serverWorld);
    }

    /**
     * Returns whether multipart parts should still be updated while no player tracks the owner.
     */
    default boolean shouldTickMultipartServerUntracked() {
        return false;
    }

    /**
     * Returns whether multipart parts should be updated on this server tick.
     */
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

    /**
     * Returns whether multipart updates should stay at full tick rate regardless of watcher distance.
     */
    default boolean shouldForceMultipartFullUpdates(ServerLevel serverWorld, List<ServerPlayer> trackingPlayers) {
        if ((Object) this instanceof LivingEntity livingEntity) {
            return livingEntity.hurtTime > 0 || livingEntity.getLastHurtByMob() != null;
        }

        return false;
    }
}
