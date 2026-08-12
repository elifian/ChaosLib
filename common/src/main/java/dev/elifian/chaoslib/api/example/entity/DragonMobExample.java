package dev.elifian.chaoslib.api.example.entity;

import dev.elifian.chaoslib.api.animatable.GeoLivingEntity;
import dev.elifian.chaoslib.api.animation.AnimatableManager;
import dev.elifian.chaoslib.api.animation.AnimationController;
import dev.elifian.chaoslib.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.api.animation.AnimationState;
import dev.elifian.chaoslib.api.animation.PlayState;
import dev.elifian.chaoslib.api.animation.RawAnimation;
import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoMultipartPartRegistrar;
import dev.elifian.chaoslib.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.api.multipart.GeoMultipartPushBehaviour;
import dev.elifian.chaoslib.multipart.collision.GeoMultipartCollisionView;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Reference flying multipart mob, spawnable with {@code /summon chaoslib:example_dragon}.
 * <p>
 * Every limb is an oriented ChaosLib hitbox bound to its bone, so the wings, neck and tail collide and
 * take hits where they are drawn while the flight animation moves them. A player can sit on its back
 * like on a pet: riding places the passenger and nothing else, so the mob keeps flying its own way.
 */
public class DragonMobExample extends PathfinderMob implements GeoLivingEntity, GeoMultipartEntity {
    private static final EntityDataAccessor<Float> ROOT_PITCH =
            SynchedEntityData.defineId(DragonMobExample.class, EntityDataSerializers.FLOAT);

    private double smoothedForwardSpeed;
    private double smoothedClimbSpeed;
    private final MoveControl airMoveControl;
    private final MoveControl groundMoveControl;
    private final PathNavigation airNavigation;
    private final PathNavigation groundNavigation;
    private int groundedTicks;
    private int airborneTicks;
    private int descendingTicks;
    private boolean gliding;
    private float renderPitch;
    private float renderPitchBefore;

    private static final double GLIDE_DESCENT_SPEED = 0.04d;
    private static final int GLIDE_STATE_HYSTERESIS_TICKS = 10;
    private static final int TAKEOFF_GROUND_TICKS = 220;
    private static final double TAKEOFF_IMPULSE = 0.62d;
    private static final int FLIGHT_STATE_HYSTERESIS_TICKS = 3;
    private static final double GROUND_MOVE_THRESHOLD = 0.0015d;
    private static final RawAnimation FLY_ANIMATION = RawAnimation.begin().thenLoop(DragonRig.ANIMATION_FLY);
    private static final RawAnimation GLIDE_ANIMATION = RawAnimation.begin().thenLoop(DragonRig.ANIMATION_GLIDE);
    private static final RawAnimation WALK_ANIMATION = RawAnimation.begin().thenLoop(DragonRig.ANIMATION_WALK);
    private static final RawAnimation IDLE_ANIMATION = RawAnimation.begin().thenLoop(DragonRig.ANIMATION_IDLE);
    private static final double RIDER_SEAT_HEIGHT = 0.42d;
    private static final double RIDER_SEAT_FORWARD = -0.15d;
    private static final double DISMOUNT_CLEARANCE = 0.6d;
    private static final double MAX_SEAT_DRIFT_SQUARED = 16.0d;
    private static final float MAX_PITCH_DEGREES = 35.0f;
    private static final float PITCH_SMOOTHING = 0.12f;
    private static final double FLIGHT_PATH_SMOOTHING = 0.2d;
    private static final double MIN_FORWARD_SPEED = 0.02d;
    private static final double MAX_STANDABLE_SLOPE_DEGREES = 50.0d;
    private static final double SLOPE_SLIDE_ACCELERATION = 0.06d;
    private static final double MAX_SLOPE_SLIDE_SPEED = 0.3d;

    public DragonMobExample(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.airMoveControl = new FlyingMoveControl(this, 10, true);
        this.groundMoveControl = new MoveControl(this);
        this.airNavigation = this.createFlyingNavigation(level);
        this.groundNavigation = new GroundPathNavigation(this, level);
        this.moveControl = this.airMoveControl;
        this.navigation = this.airNavigation;
        this.setPersistenceRequired();
    }

    private FlyingPathNavigation createFlyingNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanFloat(true);
        return navigation;
    }

    /** Flight and walking need different steering, so both are kept and swapped with the flight state. */
    private void applyMovementMode(boolean airborne) {
        PathNavigation wanted = airborne ? this.airNavigation : this.groundNavigation;
        if (this.navigation == wanted) {
            return;
        }

        this.navigation.stop();
        this.navigation = wanted;
        this.moveControl = airborne ? this.airMoveControl : this.groundMoveControl;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 120.0d)
                .add(Attributes.MOVEMENT_SPEED, 0.22d)
                .add(Attributes.FLYING_SPEED, 0.6d)
                .add(Attributes.FOLLOW_RANGE, 48.0d)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8d);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new DragonCruiseGoal(this));
        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.8d));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 16.0f));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();

        this.renderPitchBefore = this.renderPitch;
        this.renderPitch = this.entityData.get(ROOT_PITCH);
        this.updateFlightState();

        if (!this.level().isClientSide) {
            this.updateFlightPitch();
        }
    }

    @Override
//#if MC >= 1.21.1
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROOT_PITCH, 0.0f);
//#else
        //$$ protected void defineSynchedData() {
        //$$ super.defineSynchedData();
        //$$ this.entityData.define(ROOT_PITCH, 0.0f);
//#endif
    }

    private void updateFlightState() {
        this.applyMovementMode(this.isAirborne());

        if (this.onGround()) {
            this.groundedTicks++;
            this.airborneTicks = 0;
            if (!this.level().isClientSide && this.groundedTicks > TAKEOFF_GROUND_TICKS) {
                this.groundedTicks = 0;
                this.setDeltaMovement(this.getDeltaMovement().add(0.0d, TAKEOFF_IMPULSE, 0.0d));
                this.hasImpulse = true;
            }
            return;
        }

        this.airborneTicks++;
        this.groundedTicks = 0;
        this.updateGlideState();
    }

    /**
     * Flapping bobs the dragon up and down, so a raw descent test flickers between flight animations
     * every few ticks. The glide state therefore only flips after a sustained descent or climb.
     */
    private void updateGlideState() {
        boolean descending = this.getDeltaMovement().y < -GLIDE_DESCENT_SPEED;
        this.descendingTicks = descending
                ? Math.min(GLIDE_STATE_HYSTERESIS_TICKS, this.descendingTicks + 1)
                : Math.max(0, this.descendingTicks - 1);
        if (this.descendingTicks >= GLIDE_STATE_HYSTERESIS_TICKS) {
            this.gliding = true;
        } else if (this.descendingTicks == 0) {
            this.gliding = false;
        }
    }

    /** Returns whether the dragon is flying, with hysteresis so a bounce does not flip its animation. */
    public boolean isAirborne() {
        return this.airborneTicks > FLIGHT_STATE_HYSTERESIS_TICKS;
    }

    /**
     * Tilts the dragon along its flight path: the nose holds the climb or dive angle for as long as the
     * dragon keeps that path, instead of twitching on the vertical speed of a single tick.
     */
    private void updateFlightPitch() {
        if (!this.isAirborne()) {
            this.smoothedForwardSpeed = 0.0d;
            this.smoothedClimbSpeed = 0.0d;
            this.entityData.set(ROOT_PITCH, 0.0f);
            return;
        }

        double horizontal = Math.sqrt(Mth.square(this.getX() - this.xo) + Mth.square(this.getZ() - this.zo));
        double vertical = this.getY() - this.yo;
        this.smoothedForwardSpeed = Mth.lerp(FLIGHT_PATH_SMOOTHING, this.smoothedForwardSpeed, horizontal);
        this.smoothedClimbSpeed = Mth.lerp(FLIGHT_PATH_SMOOTHING, this.smoothedClimbSpeed, vertical);

        double angle = Math.toDegrees(Math.atan2(
                this.smoothedClimbSpeed,
                Math.max(this.smoothedForwardSpeed, MIN_FORWARD_SPEED)
        ));
        float target = (float) Mth.clamp(angle, -MAX_PITCH_DEGREES, MAX_PITCH_DEGREES);
        float pitch = Mth.lerp(PITCH_SMOOTHING, this.entityData.get(ROOT_PITCH), target);
        this.entityData.set(ROOT_PITCH, Math.abs(pitch) < 0.05f ? 0.0f : pitch);
    }

    /** Returns the tilt to draw this frame, interpolated so the rig does not snap once per tick. */
    public float getRenderPitchDegrees(float partialTick) {
        return Mth.lerp(partialTick, this.renderPitchBefore, this.renderPitch);
    }

    @Override
    public float getMultipartRootPitchDegrees() {
        return this.entityData.get(ROOT_PITCH);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level);
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.isVehicle() || player.isSecondaryUseActive() || this.level().isClientSide) {
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        player.startRiding(this);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty();
    }

    /** Seats the rider on the animated back bone, so the seat follows the flight bob without wobbling. */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        if (!this.hasPassenger(passenger)) {
            return;
        }

        Vec3 seat = this.seatPosition();
//#if MC >= 1.21.1
        Vec3 vehicleAttachment = passenger.getVehicleAttachmentPoint(this);
        callback.accept(
                passenger,
                seat.x - vehicleAttachment.x,
                seat.y - vehicleAttachment.y,
                seat.z - vehicleAttachment.z
        );
//#else
        //$$ callback.accept(passenger, seat.x, seat.y + passenger.getMyRidingOffset(), seat.z);
//#endif
    }

    /**
     * Returns the saddle point as a rigid offset of the animated back bone, so the rider keeps sitting on
     * the back when the dragon pitches instead of sliding through it.
     */
    private Vec3 seatPosition() {
        Vec3 fallback = this.position().add(0.0d, 0.9d + RIDER_SEAT_HEIGHT, 0.0d);
        for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(this)) {
            if (!DragonRig.BONE_BODY.equals(state.part().getTrackedBoneName())) {
                continue;
            }

            Vec3 seat = state.pose()
                    .withLocalOffset(0.0d, RIDER_SEAT_HEIGHT, RIDER_SEAT_FORWARD)
                    .position();
            return seat.distanceToSqr(this.position()) > MAX_SEAT_DRIFT_SQUARED ? fallback : seat;
        }

        return fallback;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return this.seatPosition().add(0.0d, DISMOUNT_CLEARANCE, 0.0d);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, 5, this::flightAnimation)
                .priority(0)
                .blendMode(AnimationPlaybackController.BlendMode.AVERAGE));
    }

    private PlayState flightAnimation(AnimationState<DragonMobExample> state) {
        if (this.isAirborne()) {
            return state.setAndContinue(this.gliding ? GLIDE_ANIMATION : FLY_ANIMATION);
        }

        boolean walking = this.getDeltaMovement().horizontalDistanceSqr() > GROUND_MOVE_THRESHOLD;
        return state.setAndContinue(walking ? WALK_ANIMATION : IDLE_ANIMATION);
    }

    @Override
    public void registerMultipartParts(GeoMultipartPartRegistrar registrar) {
        for (String bone : DragonRig.TRACKED_BONES) {
            registrar.track(bone);
        }
    }

    @Override
    public ResourceLocation getMultipartModelResource() {
        return DragonRig.MODEL;
    }

    @Override
    public ResourceLocation getMultipartAnimationResource() {
        return DragonRig.ANIMATION;
    }

    @Override
    public GeoMultipartPushBehaviour getMultipartPushBehaviour(GeoEntityPart<?> part, Entity entity) {
        return GeoMultipartPushBehaviour.NONE;
    }

    @Override
    public boolean hasMultipartSlopeSliding() {
        return true;
    }

    @Override
    public double getMultipartMaxStandableSlope() {
        return MAX_STANDABLE_SLOPE_DEGREES;
    }

    @Override
    public double getMultipartSlopeSlideAcceleration() {
        return SLOPE_SLIDE_ACCELERATION;
    }

    @Override
    public double getMultipartMaxSlopeSlideSpeed() {
        return MAX_SLOPE_SLIDE_SPEED;
    }

    @Override
    public boolean canMultipartPartCollideWith(GeoEntityPart<?> part, Entity entity) {
        return !this.hasPassenger(entity);
    }

    @Override
    public boolean damageMultipartPart(GeoEntityPart<?> part, DamageSource source, float amount) {
        return this.hurt(source, amount * DragonRig.damageMultiplier(part.getTrackedBoneName()));
    }

    @Override
    public int getMultipartDebugHitboxColor(String trackedBoneName) {
        return DragonRig.debugColor(trackedBoneName);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderRootDebugHitbox() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
